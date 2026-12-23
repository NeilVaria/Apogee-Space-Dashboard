package com.apogee.dashboard.debug;

import com.apogee.dashboard.core.domain.Launch;
import com.apogee.dashboard.core.domain.LaunchPrecision;
import com.apogee.dashboard.core.domain.LaunchSnapshot;
import com.apogee.dashboard.core.domain.LaunchStatus;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Debug-only deterministic synthetic launch scenarios aligned with
 * prototype/APOGEE_UI_Prototype_v1.2.html and contracts/snapshot.schema.json.
 * Never compiled into release builds.
 */
public final class SyntheticFixtureCatalog {
    public static final String SCENARIO_NORMAL = "normal";
    public static final String SCENARIO_LOADING = "loading";
    public static final String SCENARIO_EMPTY = "empty";
    public static final String SCENARIO_STALE = "stale";
    public static final String SCENARIO_DELAYED = "delayed";
    public static final String SCENARIO_HOLD = "hold";
    public static final String SCENARIO_PASSED_NET = "passed_net";
    public static final String SCENARIO_LAUNCH_FOCUS = "launch_focus";
    public static final String SCENARIO_LONG_NAMES = "long_names";

    private static final long MINUTE = 60_000L;
    private static final long HOUR = 60L * MINUTE;
    private static final long DAY = 24L * HOUR;

    public static final class ScenarioDescriptor {
        public final String id;
        public final String label;

        public ScenarioDescriptor(String id, String label) {
            this.id = id;
            this.label = label;
        }
    }

    private SyntheticFixtureCatalog() {
    }

    public static List<ScenarioDescriptor> allScenarios() {
        return Arrays.asList(
                new ScenarioDescriptor(SCENARIO_NORMAL, "Normal (Live countdown)"),
                new ScenarioDescriptor(SCENARIO_LOADING, "Loading state"),
                new ScenarioDescriptor(SCENARIO_EMPTY, "Empty schedule"),
                new ScenarioDescriptor(SCENARIO_STALE, "Stale cache (>30m)"),
                new ScenarioDescriptor(SCENARIO_DELAYED, "Delayed (+4h tentative)"),
                new ScenarioDescriptor(SCENARIO_HOLD, "On hold (suspended)"),
                new ScenarioDescriptor(SCENARIO_PASSED_NET, "Past NET (awaiting)"),
                new ScenarioDescriptor(SCENARIO_LAUNCH_FOCUS, "T16 Launch focus (<=60m)"),
                new ScenarioDescriptor(SCENARIO_LONG_NAMES, "T08 Long names (>100ch)")
        );
    }

    public static LaunchSnapshot buildScenario(String scenarioId, long anchorNowUtc) {
        String key = scenarioId != null ? scenarioId : SCENARIO_NORMAL;
        if (SCENARIO_LOADING.equals(key)) {
            return LaunchSnapshot.loading(anchorNowUtc, true);
        }
        if (SCENARIO_EMPTY.equals(key)) {
            return new LaunchSnapshot(
                    LaunchSnapshot.SCHEMA_VERSION_1,
                    anchorNowUtc - 2L * MINUTE,
                    "SYNTHETIC",
                    false,
                    true,
                    false,
                    null,
                    null,
                    Collections.<Launch>emptyList());
        }
        if (SCENARIO_LONG_NAMES.equals(key)) {
            return new LaunchSnapshot(
                    LaunchSnapshot.SCHEMA_VERSION_1,
                    anchorNowUtc - 2L * MINUTE,
                    "SYNTHETIC",
                    false,
                    true,
                    false,
                    null,
                    null,
                    buildLongNameLaunches(anchorNowUtc));
        }

        long fetchedAtUtc = SCENARIO_STALE.equals(key)
                ? anchorNowUtc - (2L * HOUR + 12L * MINUTE)
                : anchorNowUtc - 2L * MINUTE;

        List<Launch> launches = buildBaseLaunches(anchorNowUtc, key);
        String banner = null;
        String bannerLaunchId = null;

        if (SCENARIO_DELAYED.equals(key)) {
            banner = "Aurora Relay 06 delayed by 4 hours · revised launch time tentative.";
            bannerLaunchId = "syn-aurora-06";
        } else if (SCENARIO_HOLD.equals(key)) {
            banner = "Aurora Relay 06 is on hold · countdown suspended pending updated schedule.";
            bannerLaunchId = "syn-aurora-06";
        }

        return new LaunchSnapshot(
                LaunchSnapshot.SCHEMA_VERSION_1,
                fetchedAtUtc,
                "SYNTHETIC",
                false,
                true,
                false,
                banner,
                bannerLaunchId,
                launches);
    }

    private static List<Launch> buildBaseLaunches(long anchorNowUtc, String scenarioKey) {
        long primaryOffset = 6L * HOUR + 42L * MINUTE + 18_000L;
        LaunchStatus primaryStatus = LaunchStatus.SCHEDULED;
        String primarySourceStatus = "Go for Launch (Synthetic)";

        if (SCENARIO_DELAYED.equals(scenarioKey)) {
            primaryOffset += 4L * HOUR;
            primaryStatus = LaunchStatus.TENTATIVE;
            primarySourceStatus = "To Be Confirmed — Delayed (Synthetic)";
        } else if (SCENARIO_HOLD.equals(scenarioKey)) {
            primaryStatus = LaunchStatus.HOLD;
            primarySourceStatus = "On Hold (Synthetic)";
        } else if (SCENARIO_PASSED_NET.equals(scenarioKey)) {
            primaryOffset = -2L * MINUTE;
            primaryStatus = LaunchStatus.SCHEDULED;
            primarySourceStatus = "Awaiting Status Update (Synthetic)";
        } else if (SCENARIO_LAUNCH_FOCUS.equals(scenarioKey)) {
            primaryOffset = 18L * MINUTE + 35_000L;
            primaryStatus = LaunchStatus.SCHEDULED;
            primarySourceStatus = "Go for Launch — T-18m (Synthetic)";
        }

        long primaryNet = anchorNowUtc + primaryOffset;
        List<Launch> list = new ArrayList<>();
        list.add(new Launch(
                "syn-aurora-06",
                "Aurora Relay 06",
                "SpaceX",
                "Falcon 9",
                "SLC-40, Cape Canaveral",
                "Florida, USA",
                "Aurora Relay 06",
                "Synthetic fixture mission delivering a batch of communications satellites into low Earth orbit to support a distributed relay network. Illustrative B02A data only.",
                "Low Earth orbit",
                primaryNet,
                primaryNet,
                primaryNet + 45L * MINUTE,
                anchorNowUtc - 10L * MINUTE,
                LaunchPrecision.EXACT,
                primaryStatus,
                primarySourceStatus));

        long secondNet = anchorNowUtc + DAY + 2L * HOUR + 10L * MINUTE;
        list.add(new Launch(
                "syn-horizon-pf",
                "Horizon Pathfinder",
                "Rocket Lab",
                "Electron",
                "LC-1, Mahia Peninsula",
                "New Zealand",
                "Horizon Pathfinder",
                "Synthetic Earth observation flight demonstrating compact optical instrumentation from a sun-synchronous orbit. Illustrative B02A data only.",
                "Sun-synchronous orbit",
                secondNet,
                secondNet,
                secondNet + 30L * MINUTE,
                anchorNowUtc - 15L * MINUTE,
                LaunchPrecision.EXACT,
                LaunchStatus.SCHEDULED,
                "Go for Launch (Synthetic)"));

        list.add(new Launch(
                "syn-atlas-wx-01",
                "Atlas Weather 01",
                "ULA",
                "Vulcan",
                "SLC-41, Cape Canaveral",
                "Florida, USA",
                "Atlas Weather 01",
                "Synthetic meteorological spacecraft bound for geostationary transfer orbit. Launch date is day-precision only; exact time not yet confirmed.",
                "Geostationary transfer orbit",
                anchorNowUtc + 2L * DAY + 4L * HOUR,
                null,
                null,
                anchorNowUtc - 30L * MINUTE,
                LaunchPrecision.DAY,
                LaunchStatus.TENTATIVE,
                "To Be Determined (Synthetic)"));

        long fourthNet = anchorNowUtc + 3L * DAY + 7L * HOUR;
        list.add(new Launch(
                "syn-polaris-sv",
                "Polaris Survey",
                "SpaceX",
                "Falcon 9",
                "SLC-4E, Vandenberg",
                "California, USA",
                "Polaris Survey",
                "Synthetic polar-orbit research mission carrying atmospheric monitoring instruments. Illustrative B02A data only.",
                "Polar orbit",
                fourthNet,
                fourthNet,
                fourthNet + 20L * MINUTE,
                anchorNowUtc - 40L * MINUTE,
                LaunchPrecision.EXACT,
                LaunchStatus.TENTATIVE,
                "To Be Confirmed (Synthetic)"));

        list.add(new Launch(
                "syn-meridian-cg",
                "Meridian Cargo",
                "Arianespace",
                "Ariane 6",
                "ELA-4, Kourou",
                "French Guiana",
                "Meridian Cargo",
                null,
                null,
                anchorNowUtc + 5L * DAY,
                null,
                null,
                null,
                LaunchPrecision.DAY,
                LaunchStatus.TENTATIVE,
                "To Be Determined (Synthetic)"));

        list.add(new Launch(
                "syn-pioneer-img",
                "Pioneer Imaging",
                "Rocket Lab",
                "Electron",
                "LC-1, Mahia Peninsula",
                "New Zealand",
                "Pioneer Imaging",
                "Synthetic future mission with an unconfirmed launch window to verify honest Time TBC display.",
                null,
                null,
                null,
                null,
                null,
                LaunchPrecision.UNKNOWN,
                LaunchStatus.TENTATIVE,
                "To Be Determined (Synthetic)"));

        return list;
    }

    private static List<Launch> buildLongNameLaunches(long anchorNowUtc) {
        long net1 = anchorNowUtc + 3L * HOUR + 15L * MINUTE + 42_000L;
        List<Launch> list = new ArrayList<>();
        list.add(new Launch(
                "t08-long-hero",
                "International Cooperative Atmospheric & Heliospheric Polar Observation Constellation Demonstration Flight Alpha-09 (T08 Long Name Stress Test)",
                "International Cooperative Aerospace Launch Consortium",
                "Heavy Lift Reusable Orbital Configuration Block 5 Extended",
                "Orbital Launch Complex 39A North Pad Extension Facility",
                "Kennedy Space Center, Merritt Island, Florida, United States",
                "Heliospheric Polar Observation Demonstration Mission Alpha-09",
                "Synthetic T08 accessibility stress-test mission with >100-character titles, long provider and launch complex labels, and multi-sentence mission description to verify scrolling and non-clipping layout behavior at 200% font scale on a 1024x600 mdpi landscape display.",
                "Sun-Synchronous Polar Low Earth Orbit",
                net1,
                net1,
                net1 + 90L * MINUTE,
                anchorNowUtc - 15L * MINUTE,
                LaunchPrecision.EXACT,
                LaunchStatus.SCHEDULED,
                "Go for Launch (Synthetic T08)"));

        list.add(new Launch(
                "t08-long-row-1",
                "Autonomous Deep-Space Optical Communications Relay & Planetary Navigation Technology Pathfinder Flight Series Beta-14",
                "Transcontinental Orbital Transportation & Spaceflight Services",
                "Medium Lift Commercial Launch Vehicle Variant II",
                null,
                null,
                null,
                null,
                null,
                anchorNowUtc + DAY + 4L * HOUR,
                null,
                null,
                null,
                LaunchPrecision.ESTIMATED,
                LaunchStatus.TENTATIVE,
                "To Be Confirmed (Synthetic T08)"));

        list.add(new Launch(
                "t08-long-row-2",
                "Global Maritime Weather Surveillance & Ocean Altimetry Interferometric Radar Mission With Extended Polar Coverage Payload",
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                LaunchPrecision.UNKNOWN,
                LaunchStatus.UNKNOWN,
                null));

        list.add(new Launch(
                "t08-long-row-3",
                "Commercial Microgravity Pharmaceutical Manufacturing & Automated Reentry Capsule Demonstration Flight Gamma-03",
                "Orbital Logistics & Recovery Group",
                "Reusable Two-Stage Orbital Carrier",
                "Launch Complex 40",
                "Cape Canaveral, Florida",
                null,
                null,
                null,
                anchorNowUtc + 3L * DAY,
                null,
                null,
                null,
                LaunchPrecision.DAY,
                LaunchStatus.HOLD,
                "On Hold (Synthetic T08)"));

        return list;
    }
}
