package com.apogee.dashboard.data.ll2;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import com.apogee.dashboard.core.domain.DashboardEvaluation;
import com.apogee.dashboard.core.domain.DisplayCategory;
import com.apogee.dashboard.core.domain.Iso8601Parser;
import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchPrecision;
import com.apogee.dashboard.core.domain.LaunchSelector;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.LaunchStatus;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import org.junit.Test;

/**
 * B03 regression tests for LL2 v2.3.0 adapter mapping, defensive parsing,
 * deduplication, caps, and integration with LaunchSelector (T01, T05).
 */
public final class Ll2AdapterTest {
    private static final long FIXED_NOW_UTC =
            Iso8601Parser.parseUtcMillis("2026-12-23T16:00:00Z");

    private final Ll2Adapter adapter = new Ll2Adapter();

    @Test
    public void parsesValidLiveSchemaFixtureAndIntegratesWithSelector() throws Exception {
        String raw = readResource("/ll2/valid-upcoming-v230.json");
        LaunchSnapshot snapshot = adapter.parseUpcomingResponse(raw, FIXED_NOW_UTC - 60_000L);

        assertEquals(1, snapshot.getSchemaVersion());
        assertEquals("LL2", snapshot.getSource());
        assertFalse(snapshot.isSynthetic());
        assertFalse(snapshot.isPartial());
        assertEquals(6, snapshot.getLaunches().size());

        // 1. Go for Launch with full optional fields
        Launch go = snapshot.findById("ll2-sample-go-1");
        assertNotNull(go);
        assertEquals("SpaceX", go.getProvider());
        assertEquals("Falcon 9 Block 5", go.getRocket());
        assertEquals("Space Launch Complex 40", go.getSite());
        assertEquals("Cape Canaveral SFS, FL, USA", go.getLocation());
        assertEquals("Low Earth Orbit", go.getOrbit());
        assertEquals(LaunchPrecision.EXACT, go.getPrecision());
        assertEquals(LaunchStatus.SCHEDULED, go.getStatus());
        assertEquals("Go for Launch", go.getSourceStatus());
        assertTrue(go.hasValidWindow());
        assertNotNull(go.getSourceUpdatedUtc());

        // 2. Delayed/TBC launch with +02:00 offset -> normalized to 03:30 UTC
        Launch delayed = snapshot.findById("ll2-sample-delayed-2");
        assertNotNull(delayed);
        assertEquals(LaunchStatus.TENTATIVE, delayed.getStatus());
        assertEquals(LaunchPrecision.EXACT, delayed.getPrecision());
        assertEquals("Electron", delayed.getRocket()); // fallback from null full_name
        assertEquals(Iso8601Parser.parseUtcMillis("2026-12-24T03:30:00Z"), delayed.getNetUtc());

        // 3. Hold launch with null mission/pad/last_updated (must never invent missing fields)
        Launch hold = snapshot.findById("ll2-sample-hold-3");
        assertNotNull(hold);
        assertEquals(LaunchStatus.HOLD, hold.getStatus());
        assertNull(hold.getMissionName());
        assertNull(hold.getDescription());
        assertNull(hold.getSite());
        assertNull(hold.getSourceUpdatedUtc());

        // 4. Passed-NET & 5. Completed & 6. Day-only
        assertEquals(LaunchStatus.SUCCESS, snapshot.findById("ll2-sample-completed-5").getStatus());
        assertEquals(LaunchPrecision.DAY, snapshot.findById("ll2-sample-day-6").getPrecision());
        assertEquals(LaunchStatus.TENTATIVE, snapshot.findById("ll2-sample-day-6").getStatus());

        // Selector excludes terminal completed flight, skips passed-NET & hold, picks earliest exact future (go)
        DashboardEvaluation eval = LaunchSelector.evaluate(snapshot, FIXED_NOW_UTC);
        assertNotNull(eval.getFeatured());
        assertEquals("ll2-sample-go-1", eval.getFeatured().getId());
        assertEquals(DisplayCategory.COUNTDOWN, eval.getDisplayCategory());
        assertEquals(Long.valueOf(7_200L), eval.getCountdownSeconds());
        assertEquals(5, eval.getAllCandidates().size()); // 6 minus 1 completed terminal
    }

    @Test
    public void handlesDuplicatesInvalidTimestampsInvertedWindowsUnknownEnumsAndPartialSkip()
            throws Exception {
        String raw = readResource("/ll2/edge-cases-v230.json");
        LaunchSnapshot snapshot = adapter.parseUpcomingResponse(raw, FIXED_NOW_UTC);

        assertTrue("Blank-ID item skipped should mark snapshot partial", snapshot.isPartial());
        assertEquals(2, snapshot.getLaunches().size());

        // First duplicate wins; invalid NET forces UNKNOWN precision; inverted window nulled; unknown status=UNKNOWN
        Launch first = snapshot.findById("dup-id-1");
        assertNotNull(first);
        assertEquals("First Valid Duplicate Winner", first.getName());
        assertNull(first.getNetUtc());
        assertEquals(LaunchPrecision.UNKNOWN, first.getPrecision());
        assertNull(first.getWindowStartUtc());
        assertNull(first.getWindowEndUtc());
        assertEquals(LaunchStatus.UNKNOWN, first.getStatus());
        assertEquals("Future Unknown Status", first.getSourceStatus());
        assertNull(first.getSourceUpdatedUtc());

        // Unknown precision ID -> UNKNOWN; status.id=9 (Payload Deployed) -> SUCCESS
        Launch second = snapshot.findById("unknown-precision-2");
        assertNotNull(second);
        assertEquals(LaunchPrecision.UNKNOWN, second.getPrecision());
        assertEquals(LaunchStatus.SUCCESS, second.getStatus());
    }

    @Test
    public void acceptsValidEmptyResultsArray() throws Exception {
        String raw = readResource("/ll2/empty-v230.json");
        LaunchSnapshot snapshot = adapter.parseUpcomingResponse(raw, FIXED_NOW_UTC);

        assertFalse(snapshot.isPartial());
        assertFalse(snapshot.isSynthetic());
        assertTrue(snapshot.getLaunches().isEmpty());

        DashboardEvaluation eval = LaunchSelector.evaluate(snapshot, FIXED_NOW_UTC);
        assertEquals(DisplayCategory.EMPTY, eval.getDisplayCategory());
        assertNull(eval.getFeatured());
    }

    @Test
    public void rejectsMalformedJsonMissingResultsAndAllInvalidRecords() throws Exception {
        assertSchemaError("{not json");
        assertSchemaError("");
        assertSchemaError("{\"count\": 0}");
        assertSchemaError("{\"results\": \"not-an-array\"}");
        assertSchemaError(readResource("/ll2/all-invalid-v230.json"));
    }

    @Test
    public void capsLaunchCountAt20AndTruncatesOversizedStrings() throws Exception {
        StringBuilder longName = new StringBuilder();
        StringBuilder longDesc = new StringBuilder();
        for (int i = 0; i < 250; i++) {
            longName.append('A');
        }
        for (int i = 0; i < 4500; i++) {
            longDesc.append('D');
        }

        StringBuilder json = new StringBuilder("{\"results\":[");
        for (int i = 0; i < 25; i++) {
            if (i > 0) {
                json.append(',');
            }
            json.append("{\"id\":\"id-").append(i)
                    .append("\",\"name\":\"").append(i == 0 ? longName : "Mission " + i)
                    .append("\",\"net\":\"2026-12-25T00:00:00Z\",\"net_precision\":{\"id\":1},")
                    .append("\"status\":{\"id\":1,\"name\":\"Go\"},")
                    .append("\"mission\":{\"description\":\"")
                    .append(i == 0 ? longDesc : "Short")
                    .append("\"}}");
        }
        json.append("]}");

        LaunchSnapshot snapshot = adapter.parseUpcomingResponse(json.toString(), FIXED_NOW_UTC);
        assertEquals(Ll2Adapter.MAX_LAUNCHES, snapshot.getLaunches().size());
        Launch first = snapshot.getLaunches().get(0);
        assertEquals(Ll2Adapter.MAX_ID_OR_NAME_LENGTH, first.getName().length());
        assertEquals(Ll2Adapter.MAX_DESCRIPTION_LENGTH, first.getDescription().length());
    }

    @Test
    public void mapsAllVerifiedV230StatusAndPrecisionEnums() {
        assertEquals(LaunchStatus.SCHEDULED, Ll2StatusMapper.mapStatusId(1));
        assertEquals(LaunchStatus.TENTATIVE, Ll2StatusMapper.mapStatusId(2));
        assertEquals(LaunchStatus.SUCCESS, Ll2StatusMapper.mapStatusId(3));
        assertEquals(LaunchStatus.FAILURE, Ll2StatusMapper.mapStatusId(4));
        assertEquals(LaunchStatus.HOLD, Ll2StatusMapper.mapStatusId(5));
        assertEquals(LaunchStatus.IN_FLIGHT, Ll2StatusMapper.mapStatusId(6));
        assertEquals(LaunchStatus.PARTIAL_FAILURE, Ll2StatusMapper.mapStatusId(7));
        assertEquals(LaunchStatus.TENTATIVE, Ll2StatusMapper.mapStatusId(8));
        assertEquals(LaunchStatus.SUCCESS, Ll2StatusMapper.mapStatusId(9));
        assertEquals(LaunchStatus.UNKNOWN, Ll2StatusMapper.mapStatusId(null));
        assertEquals(LaunchStatus.UNKNOWN, Ll2StatusMapper.mapStatusId(42));

        assertEquals(LaunchPrecision.EXACT, Ll2PrecisionMapper.mapPrecisionId(0));
        assertEquals(LaunchPrecision.EXACT, Ll2PrecisionMapper.mapPrecisionId(1));
        assertEquals(LaunchPrecision.ESTIMATED, Ll2PrecisionMapper.mapPrecisionId(2));
        assertEquals(LaunchPrecision.ESTIMATED, Ll2PrecisionMapper.mapPrecisionId(3));
        assertEquals(LaunchPrecision.ESTIMATED, Ll2PrecisionMapper.mapPrecisionId(4));
        assertEquals(LaunchPrecision.DAY, Ll2PrecisionMapper.mapPrecisionId(5));
        assertEquals(LaunchPrecision.UNKNOWN, Ll2PrecisionMapper.mapPrecisionId(6));
        assertEquals(LaunchPrecision.MONTH, Ll2PrecisionMapper.mapPrecisionId(7));
        assertEquals(LaunchPrecision.YEAR, Ll2PrecisionMapper.mapPrecisionId(8));
        assertEquals(LaunchPrecision.YEAR, Ll2PrecisionMapper.mapPrecisionId(14));
        assertEquals(LaunchPrecision.YEAR, Ll2PrecisionMapper.mapPrecisionId(15));
        assertEquals(LaunchPrecision.UNKNOWN, Ll2PrecisionMapper.mapPrecisionId(16));
        assertEquals(LaunchPrecision.UNKNOWN, Ll2PrecisionMapper.mapPrecisionId(null));
        assertEquals(LaunchPrecision.UNKNOWN, Ll2PrecisionMapper.mapPrecisionId(-1));
    }

    @Test
    public void rejectsFractionalAndOutOfRangeIdentifiersWithoutFalseCountdown() throws Exception {
        String raw = "{\"results\":["
                + "{\"id\":\"frac-id\",\"name\":\"Fractional ID Mission\","
                + "\"net\":\"2026-12-23T18:00:00Z\","
                + "\"net_precision\":{\"id\":0.5},"
                + "\"status\":{\"id\":1.5,\"name\":\"Go for Launch\"}},"
                + "{\"id\":\"overflow-id\",\"name\":\"Overflow ID Mission\","
                + "\"net\":\"2026-12-23T18:30:00Z\","
                + "\"net_precision\":{\"id\":4294967296},"
                + "\"status\":{\"id\":4294967297,\"name\":\"Go for Launch\"}},"
                + "{\"id\":\"string-id\",\"name\":\"String ID Mission\","
                + "\"net\":\"2026-12-23T19:00:00Z\","
                + "\"net_precision\":{\"id\":\"1\"},"
                + "\"status\":{\"id\":\"1\",\"name\":\"Go for Launch\"}}"
                + "]}";

        LaunchSnapshot snapshot = adapter.parseUpcomingResponse(raw, FIXED_NOW_UTC - 30_000L);
        assertEquals(3, snapshot.getLaunches().size());

        for (Launch launch : snapshot.getLaunches()) {
            assertEquals("Status must normalize to UNKNOWN for " + launch.getId(),
                    LaunchStatus.UNKNOWN, launch.getStatus());
            assertEquals("Precision must normalize to UNKNOWN for " + launch.getId(),
                    LaunchPrecision.UNKNOWN, launch.getPrecision());
        }

        DashboardEvaluation eval = LaunchSelector.evaluate(snapshot, FIXED_NOW_UTC);
        assertFalse("Malformed IDs must never produce COUNTDOWN",
                eval.getDisplayCategory() == DisplayCategory.COUNTDOWN);
        assertNull("Countdown seconds must be suppressed for malformed IDs",
                eval.getCountdownSeconds());
    }

    @Test
    public void mapsWeeklyPrecisionConservativelyWithoutFabricatingSpecificDay() throws Exception {
        String raw = "{\"results\":[{"
                + "\"id\":\"wk-1\",\"name\":\"Weekly Estimate Mission\","
                + "\"net\":\"2026-12-28T00:00:00Z\","
                + "\"net_precision\":{\"id\":6,\"name\":\"Week\"},"
                + "\"status\":{\"id\":2,\"name\":\"To Be Determined\"}"
                + "}]}";

        LaunchSnapshot snapshot = adapter.parseUpcomingResponse(raw, FIXED_NOW_UTC - 30_000L);
        Launch wk = snapshot.findById("wk-1");
        assertNotNull(wk);
        assertEquals(LaunchPrecision.UNKNOWN, wk.getPrecision());
        assertEquals(LaunchStatus.TENTATIVE, wk.getStatus());

        DashboardEvaluation eval = LaunchSelector.evaluate(snapshot, FIXED_NOW_UTC);
        assertEquals(DisplayCategory.TIME_TBC, eval.getDisplayCategory());
        assertNull(eval.getCountdownSeconds());
        assertEquals("Time TBC", com.apogee.dashboard.core.domain.TimeFormatter.formatLaunchScheduleSummary(wk));
        assertEquals("TBC", com.apogee.dashboard.core.domain.TimeFormatter.formatRowPrimaryTime(wk));
    }

    private void assertSchemaError(String raw) {
        try {
            adapter.parseUpcomingResponse(raw, FIXED_NOW_UTC);
            fail("Expected Ll2SchemaException for input: " + raw);
        } catch (Ll2SchemaException expected) {
            // Expected
        }
    }

    private static String readResource(String path) throws Exception {
        try (InputStream in = Ll2AdapterTest.class.getResourceAsStream(path)) {
            assertNotNull("Missing test resource: " + path, in);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = in.read(buf)) != -1) {
                out.write(buf, 0, n);
            }
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        }
    }
}
