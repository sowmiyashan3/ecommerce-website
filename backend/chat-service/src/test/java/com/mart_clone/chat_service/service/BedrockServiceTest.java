package com.mart_clone.chat_service.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.mart_clone.chat_service.catalog.CatalogProduct;
import com.mart_clone.chat_service.catalog.OrderLookupClient;
import com.mart_clone.chat_service.catalog.ProductCatalogClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.core.document.Document;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.ContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ConversationRole;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseOutput;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseRequest;
import software.amazon.awssdk.services.bedrockruntime.model.ConverseResponse;
import software.amazon.awssdk.services.bedrockruntime.model.Message;
import software.amazon.awssdk.services.bedrockruntime.model.ReasoningContentBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ReasoningTextBlock;
import software.amazon.awssdk.services.bedrockruntime.model.StopReason;
import software.amazon.awssdk.services.bedrockruntime.model.ToolResultBlock;
import software.amazon.awssdk.services.bedrockruntime.model.ToolResultStatus;
import software.amazon.awssdk.services.bedrockruntime.model.ToolUseBlock;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

/** Runs the tool-use loop against a fake Bedrock (Converse API), so no AWS account is needed. */
class BedrockServiceTest {

    private final ObjectMapper mapper = new ObjectMapper();
    private final BedrockRuntimeClient bedrock = mock(BedrockRuntimeClient.class);
    private final ProductCatalogClient catalog = mock(ProductCatalogClient.class);
    private final OrderLookupClient orders = mock(OrderLookupClient.class);
    private BedrockService service;

    private final CatalogProduct yogaMat = new CatalogProduct(8L, "Yoga Mat", "6 mm mat", "FlexFit",
        new BigDecimal("799.00"), new BigDecimal("1199.00"), "Sports", new BigDecimal("4.5"), 40,
        "/images/products/yogamat.svg", true);

    @BeforeEach
    void setUp() {
        service = new BedrockService(bedrock, mapper, catalog, new ChatTools(catalog, orders, mapper));
        ReflectionTestUtils.setField(service, "modelId", "us.anthropic.test-model");
        ReflectionTestUtils.setField(service, "maxTokens", 1000);
        ReflectionTestUtils.setField(service, "temperature", "");
        ReflectionTestUtils.setField(service, "effort", "");
        when(catalog.categoryNames()).thenReturn(List.of("Sports", "Home"));
    }

    @Test
    void retrievedProductsGoIntoTheSystemPrompt() {
        when(catalog.findRelevant(any(), anyInt())).thenReturn(List.of(yogaMat));
        bedrockReplies(finalAnswer("The Yoga Mat is Rs 799."));

        BedrockService.Reply reply = service.generateResponse("need a yoga mat", List.of(), null);

        assertThat(reply.text()).isEqualTo("The Yoga Mat is Rs 799.");
        assertThat(reply.products()).containsExactly(yogaMat);
        ConverseRequest sent = sentRequests(1).get(0);
        assertThat(sent.modelId()).isEqualTo("us.anthropic.test-model");
        assertThat(sent.system().get(0).text()).contains("[id 8] Yoga Mat").contains("Rs 799.00");
        assertThat(sent.inferenceConfig().temperature()).isNull();
        assertThat(sent.toolConfig().tools()).hasSize(2);
        assertThat(sent.toolConfig().tools().get(0).toolSpec().inputSchema().json().asMap()).containsKey("properties");
        assertThat(sent.additionalModelRequestFields()).isNull();
    }

    @Test
    void effortIsSentToClaudeOnly() {
        when(catalog.findRelevant(any(), anyInt())).thenReturn(List.of());
        bedrockReplies(finalAnswer("Hi!"), finalAnswer("Hi!"));
        ReflectionTestUtils.setField(service, "effort", "low");

        service.generateResponse("hi", List.of(), null);
        ReflectionTestUtils.setField(service, "modelId", "us.amazon.nova-2-lite-v1:0");
        service.generateResponse("hi", List.of(), null);

        List<ConverseRequest> sent = sentRequests(2);
        assertThat(sent.get(0).additionalModelRequestFields().asMap().get("output_config").asMap().get("effort").asString())
            .isEqualTo("low");
        assertThat(sent.get(1).additionalModelRequestFields()).isNull();
    }

    @Test
    void toolCallIsRunAndItsResultSentBack() {
        when(catalog.findRelevant(any(), anyInt())).thenReturn(List.of());
        when(catalog.search(eq("mat"), isNull(), eq(new BigDecimal("1000")), anyInt())).thenReturn(List.of(yogaMat));
        ContentBlock reasoning = ContentBlock.fromReasoningContent(ReasoningContentBlock.fromReasoningText(
            ReasoningTextBlock.builder().text("").signature("abc").build()));
        bedrockReplies(
            toolCall(reasoning, toolUse("tu_1", "searchProducts", Document.mapBuilder()
                .putString("query", "mat").putNumber("maxPrice", 1000).build())),
            finalAnswer("Try the Yoga Mat."));

        BedrockService.Reply reply = service.generateResponse("something for exercise", List.of(), null);

        assertThat(reply.text()).isEqualTo("Try the Yoga Mat.");
        assertThat(reply.products()).containsExactly(yogaMat);
        List<Message> messages = sentRequests(2).get(1).messages();
        // user question, the model's tool call (reasoning block kept unchanged), our tool result
        assertThat(messages).hasSize(3);
        assertThat(messages.get(1).content().get(0).reasoningContent().reasoningText().signature()).isEqualTo("abc");
        ToolResultBlock result = messages.get(2).content().get(0).toolResult();
        assertThat(result.toolUseId()).isEqualTo("tu_1");
        assertThat(result.content().get(0).text()).contains("Yoga Mat").contains("/product/8");
    }

    @Test
    void guestsCannotLookUpOrders() {
        when(catalog.findRelevant(any(), anyInt())).thenReturn(List.of());
        bedrockReplies(
            toolCall(toolUse("tu_9", "getOrderStatus", Document.mapBuilder().putNumber("orderId", 5).build())),
            finalAnswer("Please sign in first."));

        service.generateResponse("where is order 5", List.of(), null);

        verifyNoInteractions(orders);
        ToolResultBlock result = sentRequests(2).get(1).messages().get(2).content().get(0).toolResult();
        assertThat(result.status()).isEqualTo(ToolResultStatus.ERROR);
        assertThat(result.content().get(0).text()).contains("not signed in");
    }

    @Test
    void signedInCustomerGetsTheirOrder() throws Exception {
        when(catalog.findRelevant(any(), anyInt())).thenReturn(List.of());
        when(orders.getOrder(5L)).thenReturn(mapper.readTree("""
            {"id":5,"orderStatus":"PAID","totalAmount":799.00,"createdAt":"2026-12-10T10:00:00",
             "items":[{"productName":"Yoga Mat","quantity":1}]}"""));
        bedrockReplies(
            toolCall(toolUse("tu_2", "getOrderStatus", Document.mapBuilder().putNumber("orderId", 5).build())),
            finalAnswer("Order 5 is paid."));

        BedrockService.Reply reply = service.generateResponse("where is order 5", List.of(), 42L);

        assertThat(reply.text()).isEqualTo("Order 5 is paid.");
        ToolResultBlock result = sentRequests(2).get(1).messages().get(2).content().get(0).toolResult();
        assertThat(result.content().get(0).text()).contains("\"status\":\"PAID\"").contains("1 x Yoga Mat");
    }

    @Test
    void historyAlternatesAndStartsWithTheUser() {
        when(catalog.findRelevant(any(), anyInt())).thenReturn(List.of());
        bedrockReplies(finalAnswer("Sure."));

        service.generateResponse("and cheaper?", List.of(
            java.util.Map.of("role", "assistant", "content", "Welcome!"),
            java.util.Map.of("role", "user", "content", "yoga mat"),
            java.util.Map.of("role", "assistant", "content", "Yoga Mat, Rs 799."),
            java.util.Map.of("role", "user", "content", "and cheaper?")), null);

        List<Message> messages = sentRequests(1).get(0).messages();
        assertThat(messages).extracting(Message::role)
            .containsExactly(ConversationRole.USER, ConversationRole.ASSISTANT, ConversationRole.USER);
        assertThat(messages.get(2).content().get(0).text()).isEqualTo("and cheaper?");
    }

    @Test
    void bedrockFailureGivesAFriendlyMessage() {
        when(catalog.findRelevant(any(), anyInt())).thenReturn(List.of());
        when(bedrock.converse(any(ConverseRequest.class))).thenThrow(new RuntimeException("boom"));

        assertThat(service.generateResponse("hi", List.of(), null).text()).contains("technical difficulties");
    }

    private static ContentBlock toolUse(String id, String name, Document input) {
        return ContentBlock.fromToolUse(ToolUseBlock.builder().toolUseId(id).name(name).input(input).build());
    }

    private static ConverseResponse toolCall(ContentBlock... blocks) {
        return response(StopReason.TOOL_USE, blocks);
    }

    private static ConverseResponse finalAnswer(String text) {
        return response(StopReason.END_TURN, ContentBlock.fromText(text));
    }

    private static ConverseResponse response(StopReason stop, ContentBlock... blocks) {
        return ConverseResponse.builder()
            .stopReason(stop)
            .output(ConverseOutput.fromMessage(Message.builder().role(ConversationRole.ASSISTANT).content(blocks).build()))
            .build();
    }

    private void bedrockReplies(ConverseResponse first, ConverseResponse... rest) {
        when(bedrock.converse(any(ConverseRequest.class))).thenReturn(first, rest);
    }

    private List<ConverseRequest> sentRequests(int count) {
        ArgumentCaptor<ConverseRequest> captor = ArgumentCaptor.forClass(ConverseRequest.class);
        verify(bedrock, times(count)).converse(captor.capture());
        return captor.getAllValues();
    }
}
