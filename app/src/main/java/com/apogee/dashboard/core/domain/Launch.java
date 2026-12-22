package com.apogee.dashboard.core.domain;

/**
 * Immutable normalized launch record matching contracts/snapshot.schema.json.
 * Canonical string IDs (launchId; future launcherConfigId/boosterId) decouple
 * views and future V1.1-V1.3 features from mutable display names.
 */
public final class Launch {
    private final String id;
    private final String name;
    private final String provider;
    private final String rocket;
    private final String site;
    private final String location;
    private final String missionName;
    private final String description;
    private final String orbit;
    private final Long netUtc;
    private final Long windowStartUtc;
    private final Long windowEndUtc;
    private final Long sourceUpdatedUtc;
    private final LaunchPrecision precision;
    private final LaunchStatus status;
    private final String sourceStatus;

    public Launch(
            String id,
            String name,
            String provider,
            String rocket,
            String site,
            String location,
            String missionName,
            String description,
            String orbit,
            Long netUtc,
            Long windowStartUtc,
            Long windowEndUtc,
            Long sourceUpdatedUtc,
            LaunchPrecision precision,
            LaunchStatus status,
            String sourceStatus) {
        if (id == null || id.trim().isEmpty()) {
            throw new IllegalArgumentException("Launch id must be non-blank");
        }
        if (name == null || name.trim().isEmpty()) {
            throw new IllegalArgumentException("Launch name must be non-blank");
        }
        this.id = id;
        this.name = name;
        this.provider = provider;
        this.rocket = rocket;
        this.site = site;
        this.location = location;
        this.missionName = missionName;
        this.description = description;
        this.orbit = orbit;
        this.netUtc = netUtc;
        this.windowStartUtc = windowStartUtc;
        this.windowEndUtc = windowEndUtc;
        this.sourceUpdatedUtc = sourceUpdatedUtc;
        this.precision = precision != null ? precision : LaunchPrecision.UNKNOWN;
        this.status = status != null ? status : LaunchStatus.UNKNOWN;
        this.sourceStatus = sourceStatus;
    }

    public String getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getProvider() {
        return provider;
    }

    public String getRocket() {
        return rocket;
    }

    public String getSite() {
        return site;
    }

    public String getLocation() {
        return location;
    }

    public String getMissionName() {
        return missionName;
    }

    public String getDescription() {
        return description;
    }

    public String getOrbit() {
        return orbit;
    }

    public Long getNetUtc() {
        return netUtc;
    }

    public Long getWindowStartUtc() {
        return windowStartUtc;
    }

    public Long getWindowEndUtc() {
        return windowEndUtc;
    }

    public Long getSourceUpdatedUtc() {
        return sourceUpdatedUtc;
    }

    public LaunchPrecision getPrecision() {
        return precision;
    }

    public LaunchStatus getStatus() {
        return status;
    }

    public String getSourceStatus() {
        return sourceStatus;
    }

    public boolean hasValidWindow() {
        return windowStartUtc != null && windowEndUtc != null && windowStartUtc <= windowEndUtc;
    }
}
