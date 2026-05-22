package com.cs2predictor.gsibridge.filter;

import com.fasterxml.jackson.databind.JsonNode;

public class GsiEventFilter {

    public static boolean isActionable(JsonNode root, boolean requireCompetitiveMode) {
        JsonNode map = root.get("map");
        if (map == null || map.isNull()) return false;

        if (!"live".equals(map.path("phase").asText())) return false;

        JsonNode allplayers = root.get("allplayers");
        if (allplayers == null || allplayers.isNull() || allplayers.isEmpty()) return false;

        if (requireCompetitiveMode && !"competitive".equals(map.path("mode").asText())) return false;

        return true;
    }
}
