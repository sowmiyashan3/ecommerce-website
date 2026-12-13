package com.mart_clone.chat_service.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mart_clone.chat_service.catalog.CatalogProduct;
import com.mart_clone.chat_service.catalog.OrderLookupClient;
import com.mart_clone.chat_service.catalog.ProductCatalogClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.util.ReflectionTestUtils;
import software.amazon.awssdk.core.SdkBytes;
import software.amazon.awssdk.services.bedrockruntime.BedrockRuntimeClient;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelRequest;
import software.amazon.awssdk.services.bedrockruntime.model.InvokeModelResponse;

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

/** Runs the tool-use loop against a fake Bedrock, so no AWS account is needed. */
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
        ReflectionTestUtils.setField(service, "modelId", "test-model");
        ReflectionTestUtils.setField(service, "maxTokens", 1000);
        ReflectionTestUtils.setField(service, "temperature", "");
        ReflectionTestUtils.setField(service, "effort", "");
        when(catalog.categoryNames()).thenReturn(List.of("Sports", "Home"));
    }

    @Test
    void retrievedProductsGoIntoTheSystemPrompt() throws Exception {
        when(catalog.findRelevant(any(), anyInt())).thenReturn(List.of(yogaMat));
        bedrockReplies("""
            {"stop_reason":"end_turn","content":[{"type":"text","text":"The Yoga Mat is Rs 799."}]}""");

        BedrockService.Reply reply = service.generateResponse("need a yoga mat", List.of(), null);

        assertThat(reply.text()).isEqualTo("The Yoga Mat is Rs 799.");
        assertThat(reply.products()).containsExactly(yogaMat);
        JsonNode sent = sentRequests(1).get(0);
        assertThat(sent.path("system").asText()).contains("[id 8] Yoga Mat").contains("Rs 799.00");
        assertThat(sent.has("temperature")).isFalse();
        assertThat(sent.path("tools")).hasSize(2);
    }

    @Test
    void toolCallIsRunAndItsResultSentBack() throws Exception {
        when(catalog.findRelevant(any(), anyInt())).thenReturn(List.of());
        when(catalog.search(eq("mat"), isNull(), any(), anyInt())).thenReturn(List.of(yogaMat));
        bedrockReplies(
            """
            {"stop_reason":"tool_use","content":[
              {"type":"thinking","thinking":"","signature":"abc"},
              {"type":"tool_use","id":"tu_1","name":"searchProducts","input":{"query":"mat","maxPrice":1000}}]}""",
            """
            {"stop_reason":"end_turn","content":[{"type":"text","text":"Try the Yoga Mat."}]}""");

        BedrockService.Reply reply = service.generateResponse("something for exercise", List.of(), null);

        assertThat(reply.text()).isEqualTo("Try the Yoga Mat.");
        assertThat(reply.products()).containsExactly(yogaMat);
        JsonNode second = sentRequests(2).get(1);
        JsonNode messages = second.path("messages");
        // user question, Claude's tool call (thinking block kept unchanged), our tool result
        assertThat(messages).hasSize(3);
        assertThat(messages.get(1).path("content").get(0).path("signature").asText()).isEqualTo("abc");
        JsonNode toolResult = messages.get(2).path("content").get(0);
        assertThat(toolResult.path("tool_use_id").asText()).isEqualTo("tu_1");
        assertThat(toolResult.path("content").asText()).contains("Yoga Mat").contains("/product/8");
    }

    @Test
    void guestsCannotLookUpOrders() throws Exception {
        when(catalog.findRelevant(any(), anyInt())).thenReturn(List.of());
        bedrockReplies(
            """
            {"stop_reason":"tool_use","content":[{"type":"tool_use","id":"tu_9","name":"getOrderStatus","input":{"orderId":5}}]}""",
            """
            {"stop_reason":"end_turn","content":[{"type":"text","text":"Please sign in first."}]}""");

        service.generateResponse("where is order 5", List.of(), null);

        verifyNoInteractions(orders);
        JsonNode toolResult = sentRequests(2).get(1).path("messages").get(2).path("content").get(0);
        assertThat(toolResult.path("is_error").asBoolean()).isTrue();
        assertThat(toolResult.path("content").asText()).contains("not signed in");
    }

    @Test
    void signedInCustomerGetsTheirOrder() throws Exception {
        when(catalog.findRelevant(any(), anyInt())).thenReturn(List.of());
        when(orders.getOrder(5L)).thenReturn(mapper.readTree("""
            {"id":5,"orderStatus":"PAID","totalAmount":799.00,"createdAt":"2026-12-10T10:00:00",
             "items":[{"productName":"Yoga Mat","quantity":1}]}"""));
        bedrockReplies(
            """
            {"stop_reason":"tool_use","content":[{"type":"tool_use","id":"tu_2","name":"getOrderStatus","input":{"orderId":5}}]}""",
            """
            {"stop_reason":"end_turn","content":[{"type":"text","text":"Order 5 is paid."}]}""");

        BedrockService.Reply reply = service.generateResponse("where is order 5", List.of(), 42L);

        assertThat(reply.text()).isEqualTo("Order 5 is paid.");
        JsonNode toolResult = sentRequests(2).get(1).path("messages").get(2).path("content").get(0);
        assertThat(toolResult.path("content").asText()).contains("\"status\":\"PAID\"").contains("1 x Yoga Mat");
    }

    @Test
    void bedrockFailureGivesAFriendlyMessage() {
        when(catalog.findRelevant(any(), anyInt())).thenReturn(List.of());
        when(bedrock.invokeModel(any(InvokeModelRequest.class))).thenThrow(new RuntimeException("boom"));

        assertThat(service.generateResponse("hi", List.of(), null).text()).contains("technical difficulties");
    }

    private void bedrockReplies(String first, String... rest) {
        InvokeModelResponse[] others = new InvokeModelResponse[rest.length];
        for (int i = 0; i < rest.length; i++) {
            others[i] = InvokeModelResponse.builder().body(SdkBytes.fromUtf8String(rest[i])).build();
        }
        when(bedrock.invokeModel(any(InvokeModelRequest.class)))
            .thenReturn(InvokeModelResponse.builder().body(SdkBytes.fromUtf8String(first)).build(), others);
    }

    private List<JsonNode> sentRequests(int count) throws Exception {
        ArgumentCaptor<InvokeModelRequest> captor = ArgumentCaptor.forClass(InvokeModelRequest.class);
        verify(bedrock, times(count)).invokeModel(captor.capture());
        List<JsonNode> bodies = new java.util.ArrayList<>();
        for (InvokeModelRequest r : captor.getAllValues()) {
            bodies.add(mapper.readTree(r.body().asUtf8String()));
        }
        return bodies;
    }
}
