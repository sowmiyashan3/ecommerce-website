package com.mart_clone.chat_service.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import software.amazon.awssdk.core.SdkNumber;
import software.amazon.awssdk.core.document.Document;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Converts between Jackson JSON and the AWS SDK's Document type (used by the Converse API). */
final class Documents {

    private Documents() {
    }

    static Document fromJson(JsonNode node) {
        if (node == null || node.isNull() || node.isMissingNode()) {
            return Document.fromNull();
        }
        if (node.isObject()) {
            Map<String, Document> map = new LinkedHashMap<>();
            node.fields().forEachRemaining(e -> map.put(e.getKey(), fromJson(e.getValue())));
            return Document.fromMap(map);
        }
        if (node.isArray()) {
            List<Document> list = new ArrayList<>();
            node.forEach(item -> list.add(fromJson(item)));
            return Document.fromList(list);
        }
        if (node.isBoolean()) {
            return Document.fromBoolean(node.booleanValue());
        }
        if (node.isNumber()) {
            return Document.fromNumber(SdkNumber.fromBigDecimal(node.decimalValue()));
        }
        return Document.fromString(node.asText());
    }

    static JsonNode toJson(Document doc, ObjectMapper mapper) {
        if (doc == null || doc.isNull()) {
            return mapper.createObjectNode();
        }
        if (doc.isMap()) {
            ObjectNode obj = mapper.createObjectNode();
            doc.asMap().forEach((k, v) -> obj.set(k, toJson(v, mapper)));
            return obj;
        }
        if (doc.isList()) {
            ArrayNode arr = mapper.createArrayNode();
            doc.asList().forEach(v -> arr.add(toJson(v, mapper)));
            return arr;
        }
        if (doc.isBoolean()) {
            return mapper.getNodeFactory().booleanNode(doc.asBoolean());
        }
        if (doc.isNumber()) {
            return mapper.getNodeFactory().numberNode(doc.asNumber().bigDecimalValue());
        }
        return mapper.getNodeFactory().textNode(doc.asString());
    }
}
