package com.apogee.dashboard.core.domain;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import org.json.JSONArray;
import org.json.JSONObject;
import org.junit.Test;

/**
 * Verifies pure-Java LaunchSelector policy matches all six canonical V1.0 synthetic
 * scenarios in test-fixtures/ plus edge cases (clock rollback, ceiling seconds, tie-break).
 */
public final class LaunchSelectorFixtureParityTest {
    private static final String[] V10_FIXTURES = {
        "empty", "fresh", "hold", "passed-net", "stale", "uncertain"
    };

    @Test
    public void matchesAllSixCanonicalV10Fixtures() throws Exception {
        File fixtureDir = resolveFixtureDir();
        assertTrue("Expected test-fixtures directory at " + fixtureDir.getAbsolutePath(),
                fixtureDir.isDirectory());

        for (String name : V10_FIXTURES) {
            File file = new File(fixtureDir, name + ".json");
            assertTrue("Missing fixture " + file.getName(), file.isFile());

            String jsonText = new String(Files.readAllBytes(file.toPath()), StandardCharsets.UTF_8);
            JSONObject root = new JSONObject(jsonText);
            long nowUtc = root.getLong("nowUtc");
            LaunchSnapshot snapshot = parseSnapshot(root.getJSONObject("snapshot"));
            JSONObject expected = root.getJSONObject("expected");

            DashboardEvaluation actual = LaunchSelector.evaluate(snapshot, nowUtc);

            String expectedFeatured = expected.isNull("featuredId")
                    ? null : expected.getString("featuredId");
            String actualFeatured = actual.getFeatured() != null
                    ? actual.getFeatured().getId() : null;
            assertEquals(name + ": featuredId", expectedFeatured, actualFeatured);

            Long expectedCountdown = expected.isNull("countdownSeconds")
                    ? null : expected.getLong("countdownSeconds");
            assertEquals(name + ": countdownSeconds", expectedCountdown, actual.getCountdownSeconds());

            assertEquals(name + ": focus", expected.getBoolean("focus"), actual.isFocusEligible());
            assertEquals(name + ": stale", expected.getBoolean("stale"), actual.isStale());

            String expectedStatus = expected.isNull("status") ? null : expected.getString("status");
            String actualStatus = actual.getFeatured() != null
                    ? actual.getFeatured().getStatus().name() : null;
            assertEquals(name + ": status", expectedStatus, actualStatus);

            assertEquals(name + ": display", expected.getString("display"), actual.getDisplayLabel());
        }
    }

    @Test
    public void clockRollbackExceeding60sDisablesCountdown() {
        long fetchedAt = 1_798_027_200_000L;
        long nowUtc = fetchedAt - 61_000L;
        Launch launch = simpleLaunch("m1", fetchedAt + 3_600_000L, LaunchPrecision.EXACT, LaunchStatus.SCHEDULED);
        LaunchSnapshot snapshot = new LaunchSnapshot(
                1, fetchedAt, "LL2", false, true, false, null, null, Collections.singletonList(launch));

        DashboardEvaluation eval = LaunchSelector.evaluate(snapshot, nowUtc);

        assertTrue(eval.isClockBad());
        assertEquals(DisplayCategory.CLOCK_WARNING, eval.getDisplayCategory());
        assertNull(eval.getCountdownSeconds());
        assertFalse(eval.isFocusEligible());
    }

    @Test
    public void ceilingSecondsRoundsUpPartialMillisecondAndExcludesTerminal() {
        long nowUtc = 1_798_027_200_000L;
        Launch cancelled = simpleLaunch("a-cancelled", nowUtc + 500L, LaunchPrecision.EXACT, LaunchStatus.CANCELLED);
        Launch tieB = simpleLaunch("b-second", nowUtc + 1_001L, LaunchPrecision.EXACT, LaunchStatus.SCHEDULED);
        Launch tieA = simpleLaunch("a-first", nowUtc + 1_001L, LaunchPrecision.EXACT, LaunchStatus.SCHEDULED);
        LaunchSnapshot snapshot = new LaunchSnapshot(
                1, nowUtc - 1_000L, "LL2", false, true, false, null, null,
                Arrays.asList(cancelled, tieB, tieA));

        DashboardEvaluation eval = LaunchSelector.evaluate(snapshot, nowUtc);

        assertNotNull(eval.getFeatured());
        assertEquals("a-first", eval.getFeatured().getId());
        assertEquals(Long.valueOf(2L), eval.getCountdownSeconds());
        assertEquals(1, eval.getUpcomingFollowing().size());
        assertEquals("b-second", eval.getUpcomingFollowing().get(0).getId());
    }

    @Test
    public void loadingSnapshotProducesLoadingCategory() {
        LaunchSnapshot loading = LaunchSnapshot.loading(1_798_027_200_000L, true);
        DashboardEvaluation eval = LaunchSelector.evaluate(loading, 1_798_027_200_000L);
        assertEquals(DisplayCategory.LOADING, eval.getDisplayCategory());
        assertNull(eval.getFeatured());
        assertNull(eval.getCountdownSeconds());
    }

    private static Launch simpleLaunch(
            String id, Long netUtc, LaunchPrecision precision, LaunchStatus status) {
        return new Launch(
                id, "Mission " + id, "Provider", "Rocket", "Pad", "Location",
                null, null, null, netUtc, null, null, null, precision, status, null);
    }

    private static File resolveFixtureDir() {
        File fromAppModule = new File("../test-fixtures");
        if (fromAppModule.isDirectory()) {
            return fromAppModule;
        }
        return new File("test-fixtures");
    }

    private static LaunchSnapshot parseSnapshot(JSONObject snap) throws Exception {
        JSONArray arr = snap.getJSONArray("launches");
        List<Launch> launches = new ArrayList<>(arr.length());
        for (int i = 0; i < arr.length(); i++) {
            JSONObject obj = arr.getJSONObject(i);
            launches.add(new Launch(
                    obj.getString("id"),
                    obj.getString("name"),
                    optString(obj, "provider"),
                    optString(obj, "rocket"),
                    optString(obj, "site"),
                    optString(obj, "location"),
                    optString(obj, "missionName"),
                    optString(obj, "description"),
                    optString(obj, "orbit"),
                    optLong(obj, "netUtc"),
                    optLong(obj, "windowStartUtc"),
                    optLong(obj, "windowEndUtc"),
                    optLong(obj, "sourceUpdatedUtc"),
                    LaunchPrecision.fromName(obj.getString("precision")),
                    LaunchStatus.fromName(obj.getString("status")),
                    optString(obj, "sourceStatus")));
        }
        return new LaunchSnapshot(
                snap.getInt("schemaVersion"),
                snap.getLong("fetchedAtUtc"),
                snap.getString("source"),
                snap.getBoolean("partial"),
                true,
                false,
                null,
                null,
                launches);
    }

    private static String optString(JSONObject obj, String key) {
        return obj.isNull(key) ? null : obj.optString(key, null);
    }

    private static Long optLong(JSONObject obj, String key) throws Exception {
        return obj.isNull(key) ? null : obj.getLong(key);
    }
}
