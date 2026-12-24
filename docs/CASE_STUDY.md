# APOGEE · Building a launch dashboard for an eleven-year-old tablet

**Neil Varia · December 2026**  
[Project and screenshots](../README.md) · [Architecture](../README.md#architecture) · [AI development workflow](../README.md#ai-development-workflow) · [Release evidence](../release/v1.3.0/RELEASE_NOTES.md)

I wanted to give my dad a desk display that would tell him when to look out for the next SpaceX launch. I already had a 2015 Amazon Fire 7. The question was whether I could trust a countdown running on a tablet with 1 GB of RAM, an old operating system and an intermittent connection.

During the final test, a launch scheduled for 22:49 UK time slipped to 23:08. Starlink Group 15-21 then went on hold. The display picked up the change and promoted the next launch without anyone touching the tablet. That sequence captured the hardest part of the project. A countdown can be accurate to the second and still give someone the wrong answer.

![APOGEE Home on the Fire 7 with a countdown and upcoming launches](screenshots/v1.3.0/home.png)

*Home on the target device. The release notes record the schedule change separately.*

## Choosing what to change

My first plan assumed Android 7.1 and a custom ROM. ADB identified Android 5.1.1, API 22, on the actual device. I couldn't establish a reliable recovery path if flashing failed. I kept stock Fire OS and changed the app's minimum API instead. That moved the uncertainty into work I could test with a small APK.

The first working slice had to answer practical questions. Could the tablet connect to Launch Library 2 with certificate validation intact? Could I read the display at 1024 × 600? Would the app give up its keep-awake request on exit? Host tests alone couldn't answer those questions.

I chose native Java and XML views, with no Google Play services dependency. I also kept the normal launcher. My dad can exit and reopen the app, and after a reboot he needs to open it himself. The old OS remains a security constraint, so the [operating guidance](../release/v1.3.0/KNOWN_LIMITATIONS.md) recommends a separate network and no personal accounts.

## Designing for a schedule that changes

I treated the launch time, its precision and the age of the observation as separate facts. A cached schedule is useful after a restart. An old time displayed as a live countdown is misleading. APOGEE stops the countdown when the data is stale or the time is approximate. Zero alone never establishes liftoff.

That decision also shaped the network code. Looking up a booster competes with checking the next launch. The app records requests across restarts and reserves four of its twelve hourly Launch Library 2 attempts for upcoming launches. During the final run, refreshes moved from fifteen-minute intervals to five minutes in Launch Focus, then back again.

The same principle applied to missing data. Two NASA Astronomy Picture of the Day probes returned HTTP 503. Those responses let us test failure handling. They told us nothing about whether a valid image would load on this tablet. I left that source disabled and kept the bundled history calendar available offline.

## How I worked with AI

I used ChatGPT to turn the gift idea into screen designs, acceptance criteria and a backlog. I set the priorities, approved hardware and release decisions, and signed the app. Codex and Gemini in Android Studio wrote and tested code. Their responsibilities changed by phase.

For the first release, Gemini implemented the core experience and Codex reviewed it. While the tablet ran its two-hour test, I kept the release candidate fixed and assigned expansion work to a separate Git worktree. Later, Codex worked on data retrieval, persistence and calculations while Gemini connected the screens. Both reviewed the other's work before the combined build went back to the tablet.

The most useful instruction was to name the evidence that would disprove a claim. Two examples changed how I ran reviews.

| Claim | What the reviewer found | What changed |
| --- | --- | --- |
| Refreshing mission details preserves user choices. | A late response could invalidate the work loading a favourite, pin or reminder. | Preference actions gained a separate sequence counter so a screen refresh could no longer supersede them. |
| The navigation run established peak memory use. | All ten intermediate memory fields were blank. The baseline had been reported as the peak. | I retained the valid start and end readings, accepted the MVP evidence gap and required fresh samples for the expansion. |

These findings needed different responses. The first required a code change. The second required a narrower claim and a better measurement. Keeping that distinction explicit helped me decide when another implementation cycle was worthwhile.

## What the signed release demonstrated

The [v1.3.0 device run](../release/v1.3.0/RELEASE_NOTES.md) covered an in-place upgrade from v1.0.0, recovery from a force-stop with Wi-Fi off, notification navigation and two text sizes. The extended run lasted **120.2 minutes** on the Fire 7.

| Observation | What it supports |
| --- | --- |
| One process throughout, no recorded crashes or application-not-responding events | The app stayed running for this test window. |
| 18 successful schedule refreshes | The device followed a changing live schedule, including a hold. |
| 33.35 MiB highest sampled proportional set size (PSS) | Recorded memory use stayed below the 120 MiB budget at the sampling points. |

The [integration record](STATUS.md) also reports 148 JVM tests run against each build variant, 18 Python tests, 12 synthetic scenarios and ten recorded provider responses replayed offline. Running the same suite twice checks both builds without doubling the number of distinct tests.

I accepted two measurement limits. Sampling can miss short memory spikes, and frame rendering time excludes parts of the delay between a tap and a visible response. I wouldn't quote a continuous memory peak or a touch latency percentile from this evidence.

## What I would reuse

For my next project I'd keep one writer per change, a reviewer with access to the underlying evidence, and a stable build for device tests. I'd also test the measurement scripts before starting a long run. A five-second check that rejects an empty memory field would have saved a full round of review.

The biggest change in my own practice was learning to ask a more precise question at handoff. **Which build did you test, what did you observe, and what remains unknown?** That gave me a basis for deciding what was ready to ship.

[Back to APOGEE](../README.md) · [Platform decision](adrs/009-stock-fire-api22.md) · [Review process](AI_WORKFLOW.md)
