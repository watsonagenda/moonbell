# The science behind Moonbell

Moonbell is a behavioral bedtime companion, not a medical device. This document explains
what the default ritual is, why each step exists, how strong the evidence is, and where
the protocol's limits are. It is written to be read by users and contributors alike.

## The model: two processes, one anchor

Sleep timing is governed by two interacting systems:

- **Process S** — homeostatic sleep pressure that builds during wakefulness. Caffeine
  blocks adenosine signalling, so it effectively masks this pressure for hours
  ([Drake et al., 2013](https://doi.org/10.5664/jcsm.3170)).
- **Process C** — the circadian clock, which is anchored by light exposure and by a
  consistent sleep–wake schedule ([Borbély et al., 2016](https://doi.org/10.1111/jsr.12371)).

Moonbell therefore anchors on a **fixed morning wake time** and computes everything
backwards from a chosen lights-out time. Consistent timing matters on its own: larger
workday–weekend shifts (social jetlag) are associated with worse metabolic and sleep
outcomes ([Wittmann et al., 2006](https://doi.org/10.1080/07420520500545979)), and sleep
regularity predicts health outcomes more strongly than duration alone
([Windred et al., 2024](https://doi.org/10.1093/sleep/zsad253)).

Adults need at least 7 hours of sleep; 7–9 hours is the practical range, with ~15–20
minutes of normal sleep-onset latency on top
([Watson et al., 2015](https://doi.org/10.5665/sleep.4716);
[Boulos et al., 2019](https://doi.org/10.1016/S2213-2600(19)30057-8)). The default
21:30 → 06:30 window gives 9 hours in bed — about 8.5 hours of sleep after latency.

## The default protocol (example: 21:00 lights-out)

Offsets are minutes relative to *your* lights-out time, so the whole evening shifts
when you change your bedtime. Evidence grades are honest: **strong**, **moderate**, or
**weak** (a comfort rule with limited causal evidence).

| Time | Step | Purpose | Evidence |
|---|---|---|---|
| 13:00 | **Last caffeine** | Stop coffee, strong tea, cola, energy drinks — 400 mg six hours before bed cuts sleep by ~41 minutes. | strong |
| 17:00 | **Last alcoholic drink** | Alcohol shortens sleep onset but fragments the second half of the night. | moderate |
| 18:00 | **Finish dinner** | A moderate meal by 18:00; going to bed overly full can worsen reflux and comfort. | weak |
| 18:30 | **End hard workouts** | A comfort rule, not a prohibition — evening exercise doesn't harm most people's sleep. | weak |
| 19:00 | **Dim lights, warm screens** | Evening light suppresses melatonin and delays the clock; drop the light level and warmth up the screens. | moderate |
| 19:30 | **Wrap up work** | Leave work chat and close the laptop — a clean boundary between work and wind-down. | weak |
| 19:45 | **Warm shower or bath** | 40–42.5 °C for ≥10 min, finishing 1–1.5 h before bed; the later core-temperature drop helps sleep onset. | moderate |
| 20:00 | **Phone to the hallway** | The charger lives outside the bedroom — the alarm still rings, the temptation cue is gone. | moderate |
| 20:15 | **Bedroom to sleep mode** | Pajamas, teeth, wash, then cool/dark/quiet. The same short sequence every night is the cue. | weak |
| 20:30 | **Brain-dump tomorrow's list** | Five minutes writing specific tasks, then close the notebook; offloading open loops speeds sleep onset. | moderate |
| 20:45 | **In bed with a paper book** | Only if drowsy: print under a dim lamp, or slow breathing. No feeds, no short videos. | moderate |
| 21:00 | **Lights out** | The escalation system runs for up to 45 minutes, then stops; optional quiet late-night checkpoints may follow. | strong |

### Key sources for the steps

- **Caffeine** — Drake et al., 2013, *J Clin Sleep Med*: 400 mg at 0/3/6 h before bed;
  even the 6-hour group lost ~41 minutes of sleep.
- **Evening light** — Chang et al., 2015, *PNAS*: evening e-reader use suppressed
  melatonin, delayed circadian phase, and reduced next-morning alertness.
  The light-dimming habit is further supported by evening-light guidance
  ([Blume et al., 2019](https://doi.org/10.1007/s11818-019-00215-x)).
- **Warm bath/shower** — Haghayegh et al., 2019, *Sleep Med Rev*: passive body heating
  1–2 hours before bedtime shortens sleep onset and improves sleep quality.
- **Bedtime to-do list** — Scullin et al., 2018, *J Exp Psychol Gen*: writing a to-do
  list at bedtime reduced sleep-onset latency in a polysomnography study.
- **Phone in the bedroom** — Exelmans & Van den Bulck, 2016, *Soc Sci Med*: bedtime
  phone use is associated with shorter, later, and less restorative sleep.
- **Sleep hygiene umbrella** — Irish et al., 2015, *Sleep Med Rev*: a review of the
  empirical evidence behind sleep-hygiene recommendations; used as the honest baseline
  for the weaker steps.
- **Alcohol** — Ebrahim et al., 2013, *Alcohol Clin Exp Res*: alcohol reduces sleep
  latency but increases fragmentation and suppresses REM in the second half of the night.

## The escalation design

The hard part of a bedtime app is not knowing when bedtime is — it's the last hour
before it. Bedtime procrastination is a self-regulation failure, not an information gap
([Kroese et al., 2014](https://doi.org/10.3389/fpsyg.2014.00611)): a single gentle ping
is easy to dismiss when willpower is depleted. Moonbell therefore uses a **short,
escalating cue cascade** with a hard stop:

| Wave | Timing | Character |
|---|---|---|
| 1 | Lights-out (T+0) | Warm, personal: "It's 21:00 — time to sleep." Primary action: **Confirm bedtime**. |
| 2 | +10 min | Direct, consequence-focused; sound + vibration on the alarm channel. |
| 3 | +20 min | Firmer: "You're still up. Phone down, eyes closed." |
| 4 | +30 min | Final alarm-style full-screen reminder. |
| Repeats | +35, +40, +45 | Final wave repeats every five minutes, then stops for the night. |

Stopping at ~45 minutes is deliberate. People already receive around 63 notifications a
day ([Pielot et al., 2014](https://doi.org/10.1145/2628363.2628364)); salience comes from
a **distinct channel and changing modality** (visual → sound → alarm), not from ringing
all night. Ringing until morning would also poison the morning wake anchor and make
future bedtime cues easier to ignore.

Any of these ends the cascade immediately:

- tapping **Confirm bedtime** (or holding the moon on the full-screen screen),
- acknowledging from the notification.

The bedtime channel uses `AudioAttributes.USAGE_ALARM`, so it sounds through Do Not
Disturb when the system's "allow alarms" switch is on — no notification-policy access
required.

## Behavior change, honestly

- **Implementation intentions work.** "If it is 21:00, then I put my phone on the
  charger and get into bed" — if–then planning has a medium-to-large effect across
  dozens of studies ([Gollwitzer & Sheeran,
  2006](https://doi.org/10.1016/S0065-2601(06)38002-1)). Moonbell's fixed cue order is
  one big implementation intention.
- **Habits take weeks.** In a real-world study the median time to automaticity was
  about 66 days ([Lally et al., 2010](https://doi.org/10.1002/ejsp.674)). A cumulative
  record is a support, not a verdict.
- **Friction beats education.** Moving the charger out of the bedroom removes a cue;
  another reminder to "sleep more" does not.

## What Moonbell is not

- Not a treatment for insomnia. If sleep-onset latency stays above ~30 minutes for
  weeks, keep the wake anchor fixed, move lights-out 15 minutes later for a week, and
  consider CBT-I — the first-line treatment for chronic insomnia
  ([Boulos et al., 2019](https://doi.org/10.1016/S2213-2600(19)30057-8)).
- Not a sleep tracker. It does not claim to measure sleep.
- Not a doomscroll blocker. Optional app-blocking may come later; the core product is
  cues, friction, and a bedtime that actually happens.

## Changing the protocol

The default ritual lives in
[`WindDownProtocol.kt`](../app/src/main/java/io/github/watsonagenda/moonbell/domain/WindDownProtocol.kt).
Each step has an `offsetMinutes` relative to lights-out, an evidence grade, and a
citation label. The escalation schedule lives in `Escalation` in
[`SleepPlan.kt`](../app/src/main/java/io/github/watsonagenda/moonbell/domain/SleepPlan.kt).
Unit tests pin both.

## References

1. Irish, L. A., et al. (2015). The role of sleep hygiene in promoting public health: A review of empirical evidence. *Sleep Medicine Reviews*. https://doi.org/10.1016/j.smrv.2014.10.001
2. Borbély, A. A., et al. (2016). The two-process model of sleep regulation: a reappraisal. *Journal of Sleep Research*. https://doi.org/10.1111/jsr.12371
3. Wittmann, M., et al. (2006). Social jetlag: misalignment of biological and social time. *Chronobiology International*. https://doi.org/10.1080/07420520500545979
4. Watson, N. F., et al. (2015). Recommended amount of sleep for a healthy adult: a joint consensus statement of the AASM and SRS. *Sleep*. https://doi.org/10.5665/sleep.4716
5. Drake, C., et al. (2013). Caffeine effects on sleep taken 0, 3, or 6 hours before going to bed. *Journal of Clinical Sleep Medicine*. https://doi.org/10.5664/jcsm.3170
6. Chang, A.-M., et al. (2015). Evening use of light-emitting eReaders negatively affects sleep, circadian timing, and next-morning alertness. *PNAS*. https://doi.org/10.1073/pnas.1418490112
7. Haghayegh, S., et al. (2019). Before-bedtime passive body heating by warm shower or bath to improve sleep: A systematic review and meta-analysis. *Sleep Medicine Reviews*. https://doi.org/10.1016/j.smrv.2019.04.008
8. Scullin, M. K., et al. (2018). The effects of bedtime writing on difficulty falling asleep: A polysomnographic study comparing to-do lists and completed activity lists. *Journal of Experimental Psychology: General*. https://doi.org/10.1037/xge0000374
9. Stutz, J., et al. (2019). Effects of evening exercise on sleep in healthy participants: a systematic review and meta-analysis. *Sports Medicine*. https://doi.org/10.1007/s40279-018-1015-0
10. Ebrahim, I. O., et al. (2013). Alcohol and sleep I: effects on normal sleep. *Alcoholism: Clinical and Experimental Research*. https://doi.org/10.1111/acer.12006
11. Crispim, C. A., et al. (2011). The impact of sleep and circadian timing on energy balance. *Journal of Clinical Sleep Medicine*. https://doi.org/10.5664/jcsm.1476
12. Okamoto-Mizuta, K., et al. (2012). Effects of thermal environment on sleep and circadian rhythm. *Journal of Physiological Anthropology*. https://doi.org/10.1186/1880-6805-31-14
13. Exelmans, L., & Van den Bulck, J. (2016). Bedtime mobile phone use and sleep in adults. *Social Science & Medicine*. https://doi.org/10.1016/j.socscimed.2015.11.037
14. Kroese, F. M., et al. (2014). Bedtime procrastination: a self-regulation perspective on sleep insufficiency. *Frontiers in Psychology*. https://doi.org/10.3389/fpsyg.2014.00611
15. Gollwitzer, P. M., & Sheeran, P. (2006). Implementation intentions and goal achievement: a meta-analysis of effects and processes. *Advances in Experimental Social Psychology*. https://doi.org/10.1016/S0065-2601(06)38002-1
16. Lally, P., et al. (2010). How are habits formed: modelling habit formation in the real world. *European Journal of Social Psychology*. https://doi.org/10.1002/ejsp.674
17. Pielot, M., et al. (2014). An in-situ study of mobile phone notifications. *MobileHCI*. https://doi.org/10.1145/2628363.2628364
18. Boulos, M. I., et al. (2019). Insomnia. *The Lancet Respiratory Medicine*. https://doi.org/10.1016/S2213-2600(19)30057-8
19. Windred, D. P., et al. (2024). Sleep regularity is a stronger predictor of mortality risk than sleep duration. *Sleep*. https://doi.org/10.1093/sleep/zsad253
20. Blume, C., et al. (2019). Effects of light on human circadian rhythms, sleep and mood. *Somnologie*. https://doi.org/10.1007/s11818-019-00215-x
