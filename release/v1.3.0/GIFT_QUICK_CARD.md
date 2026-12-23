# APOGEE v1.3.0 — Quick Guide

**Your desk space launch & orbital display**

- **Five top-bar sections:** Tap **Home**, **Launches**, **SpaceX**, **Explore**, or **Track** along the top bar to switch views cleanly at any time.
- **Home (Next launch & countdown):** Shows the next scheduled rocket launch with a live countdown whenever an exact future launch time is available — labeled **T− SCHEDULED COUNTDOWN** (`SCHEDULED`) or **T− TENTATIVE COUNTDOWN** (`TENTATIVE`). Approximate or unconfirmed schedules pause the live countdown honestly. Pinning a mission adds a one-tap **Pinned** banner above the dashboard.
- **Launch Focus (under 60 minutes):** Within an hour of a fresh, exact *Scheduled* or *Tentative* launch, APOGEE switches to a high-legibility countdown view (`Planned launch time · not live telemetry`). Tap **‹ Dashboard** to return at any time, or **Mission details ›** to inspect the mission.
- **Mission details:** Tap any launch card or row to open **Mission** (timing, UK + UTC reference, launch window, description, verified Official Webcast + offline QR code), **Vehicle & payload** (provider, rocket, pad, cached stage/booster/recovery facts), and **Updates** (LL2 mission updates and locally observed schedule changes). Tap **Favourite**, **Pin to Home**, or **15m Reminder** directly along the top bar.
- **Launches:** Browse **Upcoming** with local **Provider**, **Rocket**, and **Country** filters, review saved **Favourites**, or search cached past launches in **History (LL2)** (load up to 10 pages on demand).
- **SpaceX hub:** Inspect annual SpaceX cadence statistics (from your cached history), Falcon 9 **Boosters**, documented flight **Leaderboard**, and verified **Starship** launch milestones.
- **Explore:** Browse **Today in space** (offline Space Shuttle & Apollo history calendar), spaceflight **News** (Spaceflight News API v4), and **Rockets & compare** (LL2 launcher catalogue with side-by-side comparison). *(NASA APOD is currently disabled while NASA's upstream API service is degraded.)*
- **Track (ISS & local flyovers):** Displays the ISS orbital ground track over an offline world map and up to four upcoming local flyover predictions calculated on-device from cached CelesTrak orbital elements (`not live telemetry`). Enter your latitude and longitude and tap **Save site** to customize your observing location (default: Wickford `51.61, 0.52`).
- **Display Settings (gear icon, top-right):**
  - **Keep screen awake:** Keeps the display on while APOGEE is open on your desk.
  - **Brightness (`Normal` / `Dim` / `Night`) & Automatic Night Schedule (UK):** Dims APOGEE automatically during UK night hours without altering permanent Fire OS brightness.
  - **Home dashboard layout:** Toggle SpaceX-focused mode, card order, overview card, and calm ambient card rotation.
  - **Exit fullscreen / Enter fullscreen:** Shows or hides Fire OS system bars while staying inside APOGEE.
  - **Exit APOGEE:** Safely closes APOGEE, returns to Fire Launcher, and immediately restores normal navigation bars, brightness, and screen sleep.
- **After a tablet restart:** Unlock the tablet and tap the **APOGEE** icon on the home screen to reopen the display.

*Data sources: Launch Library 2 (The Space Devs), CelesTrak (Dr T.S. Kelso / 18 SDS), Spaceflight News API v4, Natural Earth, and offline NASA historical records.*
