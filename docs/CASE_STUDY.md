# APOGEE · Building a launch dashboard for an eleven-year-old tablet

**Neil Varia · December 2026**  
[Project and screenshots](../README.md) · [Architecture](../README.md#architecture) · [AI development workflow](../README.md#ai-development-workflow) · [Release evidence](../release/v1.3.0/RELEASE_NOTES.md)

I wanted to give my dad a desk display that would tell him when to look out for the next SpaceX launch. I already had a 2015 Amazon Fire 7. The question was whether I could trust a countdown running on a tablet with 1 GB of RAM, an old operating system and an intermittent connection.

During the final test, a launch scheduled for 22:49 UK time slipped to 23:08. Starlink Group 15-21 then went on hold. The display picked up the change and promoted the next launch without anyone touching the tablet. That sequence captured the hardest part of the project. A countdown can be accurate to the second and still give someone the wrong answer.

![APOGEE Home on the Fire 7 with a countdown and upcoming launches](screenshots/v1.3.0/home.png)

*Home on the target device. The release notes record the schedule change separately.*

## 1. From a Christmas gift to a working Android app

I started with a budget of £50 for a compact display. Finding the old tablet changed the brief. I could spend the time making the information useful from across a desk, with more detail one tap away. The Christmas deadline gave me a reason to separate the essentials from the features I wanted to experiment with.

I used an interactive HTML prototype to try the layout at the tablet's actual resolution. I wanted the next launch to be readable without scrolling. A tap could reveal the launch window and mission details, and the countdown could take over the display in the final hour. I also designed the less exciting screens early. What would my dad see on the first morning the Wi-Fi was down? What would replace the countdown if the launch went on hold?

### Testing the hardware assumption

My first plan assumed Android 7.1 and a custom ROM. ADB identified Android 5.1.1, API 22, on the actual device. I couldn't establish a reliable recovery path if flashing failed. I kept stock Fire OS and changed the app's minimum API instead. That moved the uncertainty into work I could test with a small APK.

The first working slice had to answer practical questions. Could the tablet connect to Launch Library 2 with certificate validation intact? Could I read the display at 1024 × 600? Would the app give up its keep-awake request on exit? Host tests alone couldn't answer those questions.

I chose native Java and XML views, with no Google Play services dependency. I also kept the normal launcher. My dad can exit and reopen the app, and after a reboot he needs to open it himself. The old OS remains a security constraint, so the [operating guidance](../release/v1.3.0/KNOWN_LIMITATIONS.md) recommends a separate network and no personal accounts.

### Protecting the first release

I gave v1.0.0 a clear finish line. My dad needed to be able to open the app, see the next launch, explore the schedule and return to the countdown. He also needed to understand when the tablet had lost contact with the provider. I kept a signed copy of that version while the wider feature set took shape.

For v1.3.0 I grouped the expansion into nine bundles. The five destinations in the finished app reflect different questions. Home answers “What's next?”, Launches lets you find a specific mission, and SpaceX shows how often the company has flown. Explore adds historical context and rocket comparisons. Track answers a different question altogether, “Can I see the ISS from here?”

## 2. Engineering a dashboard I could trust

### When should the clock stop?

I treated the launch time, its precision and the age of the observation as separate facts. A cached schedule is useful after a restart. An old time displayed as a live countdown is misleading. APOGEE stops the countdown when the data is stale or the time is approximate. Zero alone never establishes liftoff.

That decision also shaped the network code. Looking up a booster competes with checking the next launch. The app records requests across restarts and reserves four of its twelve hourly Launch Library 2 attempts for upcoming launches. During the final run, refreshes moved from fifteen-minute intervals to five minutes in Launch Focus, then back again.

A reminder has the same problem as the countdown. A launch might move after someone asks for a notification. APOGEE uses a local Android alarm and checks the mission again at delivery time. Tapping the notification opens that mission directly. Fire OS can delay the alarm, so I describe the fifteen-minute reminder as approximate.

### What belongs on the tablet?

The upcoming schedule, a mission's history and a user's choices change at different rates. SQLite stores mission records and locally observed schedule changes. That lets the Updates screen show what the tablet saw alongside reports from the provider. If the tablet was offline for three hours, it cannot reconstruct every change that happened in between. The same boundary applies to SpaceX launch statistics. Counts describe the history loaded on the device.

For ISS tracking, I chose to download orbital elements from CelesTrak and calculate the station's position locally using the SGP4 orbital model. The tablet draws the ground track on a bundled map and predicts up to four passes for the selected site. A dedicated background worker handles the calculations and cancels outstanding work when the user leaves the screen. That keeps the queue for ordinary data reads available while the forecast runs.

An overhead pass can happen in daylight. To flag a potentially visible pass, the station must be sunlit at its highest point, reach at least 10° elevation and have the Sun at least 6° below the observer's horizon. Cloud cover still matters. When the orbital data gets too old, the app stops offering predictions.

The same principle applied to missing data. Two NASA Astronomy Picture of the Day probes returned HTTP 503. Those responses let us test failure handling. They told us nothing about whether a valid image would load on this tablet. I left that source disabled and kept the bundled history calendar available offline.

### Dividing the work between agents

I used ChatGPT to turn the gift idea into screen designs, acceptance criteria and a backlog. I set the priorities, approved hardware and release decisions, and signed the app. Codex and Gemini in Android Studio wrote and tested code. Their responsibilities changed by phase.

For the first release, Gemini implemented the core experience and Codex reviewed it. While the tablet ran its two-hour test, I kept the release candidate fixed and assigned expansion work to a separate Git worktree. Later, Codex worked on data retrieval, persistence and calculations while Gemini connected the screens. Both reviewed the other's work before the combined build went back to the tablet.

I kept the detailed rules in shared specifications. The short [agent instructions](../AGENTS.md) point both tools to the same acceptance criteria. Each assignment identified its starting commit, the files the writer could change and the evidence the reviewer would need. For the expansion, a shared integration plan defined which data the screens could request and what to display when a field was missing.

This took more preparation than asking both tools to start coding. It paid off when the two branches came together. I could tell whether a missing booster record came from the provider response, the stored model or the screen, and assign the investigation to the right writer.

## 3. Reviewing the evidence and deciding to ship

### How two overlapping actions could lose a favourite

Consider opening a mission, tapping Favourite and immediately refreshing the details. The app now has two operations in progress. If it treats every new operation as replacing the previous one, a perfectly valid result for the favourite can be discarded. The screen can look correct whenever the requests happen to complete in the expected order.

Codex identified this risk while reviewing Gemini's UI. The correction gave preference actions a separate sequence counter. A newer mission refresh could invalidate an older refresh while leaving the favourite, pin and reminder work alone. That gave me a much better review question for future changes. Which earlier actions should this new action actually cancel?

### Two reports that needed a closer look

During the first release's soak test, the device log contained 24 fatal error headers. The reviewer matched timestamps and process IDs to an Amazon Alexa process. APOGEE's process ID stayed the same. That distinction mattered because the log covered the whole tablet. Counting every fatal line as an app crash would have sent us investigating the wrong software.

The navigation test had the opposite problem. The summary looked reassuring, but all ten intermediate memory fields were empty. The reported peak was just the starting value. I retained the valid before-and-after measurements, accepted the gap for the MVP and required fresh samples for the expanded release. I'd now run a short rehearsal that fails as soon as a required measurement comes back empty.

### What the signed release demonstrated

The [integration record](STATUS.md) reports 148 JVM tests run against each build variant, 18 Python tests, 12 synthetic scenarios and ten saved provider responses replayed offline. The same JVM tests ran twice. Synthetic scenarios let us reproduce uncommon states like a launch time passing without confirmation. Recorded responses checked the assumptions we made about real provider data.

I signed v1.3.0 with the original release identity. The [device checks](../release/v1.3.0/RELEASE_NOTES.md) confirmed that an in-place upgrade preserved the cached schedule. They also covered recovery after a force-stop with Wi-Fi off, opening a mission from a notification, and reading the interface at 100% and 200% font scaling.

| Observation | What it supports |
| --- | --- |
| One process throughout, no recorded crashes or application-not-responding events | The app stayed running for the 120.2-minute soak. |
| 18 successful schedule refreshes | The device followed a changing live schedule, including a hold. |
| 33.35 MiB highest sampled proportional set size (PSS) | Recorded memory use stayed below the 120 MiB budget at the sampling points. |

### What I took away

My biggest improvement was learning to separate the work I could delegate from the decisions I needed to own. I could ask an agent to investigate a crash, trace a stale response or compare two builds. I still had to decide whether an old operating system was acceptable for a gift, which features to leave off and how much uncertainty I could accept at release.

I now finish a handoff with three questions. **Which build did you test, what did you observe, and what remains unknown?** In this project those questions helped me keep a working gift ready while continuing to experiment.

[Back to APOGEE](../README.md) · [Platform decision](adrs/009-stock-fire-api22.md) · [Review process](AI_WORKFLOW.md)
