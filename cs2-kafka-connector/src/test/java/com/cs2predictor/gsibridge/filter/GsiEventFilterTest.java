package com.cs2predictor.gsibridge.filter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class GsiEventFilterTest {

    private static final ObjectMapper MAPPER = new ObjectMapper();

    private static JsonNode parse(String json) throws Exception {
        return MAPPER.readTree(json);
    }

    @Test
    void menuMessage_noMapNode_isNotActionable() throws Exception {
        assertFalse(GsiEventFilter.isActionable(
                parse("{\"provider\":{\"steamid\":\"123\"}}"), true));
    }

    @Test
    void warmupMessage_mapPhaseNotLive_isNotActionable() throws Exception {
        assertFalse(GsiEventFilter.isActionable(
                parse("{\"map\":{\"phase\":\"warmup\",\"mode\":\"competitive\"},\"allplayers\":{\"1\":{}}}"), true));
    }

    @Test
    void missingAllplayers_isNotActionable() throws Exception {
        assertFalse(GsiEventFilter.isActionable(
                parse("{\"map\":{\"phase\":\"live\",\"mode\":\"competitive\"}}"), true));
    }

    @Test
    void emptyAllplayers_isNotActionable() throws Exception {
        assertFalse(GsiEventFilter.isActionable(
                parse("{\"map\":{\"phase\":\"live\",\"mode\":\"competitive\"},\"allplayers\":{}}"), true));
    }

    @Test
    void liveCompetitiveRound_isActionable() throws Exception {
        assertTrue(GsiEventFilter.isActionable(
                parse("{\"map\":{\"phase\":\"live\",\"mode\":\"competitive\"},\"allplayers\":{\"1\":{}}}"), true));
    }

    @Test
    void liveNonCompetitive_requireCompetitiveModeTrue_isNotActionable() throws Exception {
        assertFalse(GsiEventFilter.isActionable(
                parse("{\"map\":{\"phase\":\"live\",\"mode\":\"deathmatch\"},\"allplayers\":{\"1\":{}}}"), true));
    }

    @Test
    void liveNonCompetitive_requireCompetitiveModeFalse_isActionable() throws Exception {
        assertTrue(GsiEventFilter.isActionable(
                parse("{\"map\":{\"phase\":\"live\",\"mode\":\"deathmatch\"},\"allplayers\":{\"1\":{}}}"), false));
    }

    @Test
    void freezetimeRoundPhase_doesNotBlockEvent() throws Exception {
        // round.phase filtering is Spark's job; bridge forwards these unchanged
        assertTrue(GsiEventFilter.isActionable(
                parse("{\"map\":{\"phase\":\"live\",\"mode\":\"competitive\"},\"round\":{\"phase\":\"freezetime\"},\"allplayers\":{\"1\":{}}}"), true));
    }

    @Test
    void realWorldPayload_isActionable_andSteamIdExtracted() throws Exception {
        JsonNode root = MAPPER.readTree(Path.of("gsi-payload.txt").toFile());

        assertTrue(GsiEventFilter.isActionable(root, true));

        // verify the Kafka partition key resolves correctly
        assertEquals("76561198329629332", root.path("provider").path("steamid").asText(null));
    }
}
