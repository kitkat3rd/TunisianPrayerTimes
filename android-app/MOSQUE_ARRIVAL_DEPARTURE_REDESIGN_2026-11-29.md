# Mosque arrival and departure: faster decisions (2026-11-29)

This note replaces the arrival cue, the departure rules and the sampling rules of
`MOSQUE_SILENCING_ADAPTIVE_PLAN_2026-11-25.html`. The rules that confirm a visit (a stop indoors, a
measured walk in, a stop at the edge) are unchanged. Detector version in reports: 2.

## Why

Eighteen recorded walks at one mosque showed three causes of delay, none of them a missing special case:

1. The crossing was usually seen by balanced readings, one every half minute. Precise readings started
   only after the wall had been crossed.
2. The first reading indoors was refused unless its accuracy was under 10 m and an earlier reading was
   clear of the wall by its whole radius plus 8 m.
3. Leaving waited for 20 seconds of readings clear of the wall, or matched the way out against the way in.

## Rules now

**Silence starts** when someone measured walking towards the mosque comes within 10 m of its wall, or
as near as their accuracy circle reaches. Measured means the wall is nearer than at a reading of the last
minute by 8 m, or by three quarters of the two readings' radii together if that is more. Someone who
saved the mosque and walks up to it is almost always coming in. Without a measured approach it starts at
the first reading whose centre is indoors after a measured walk, or whose whole accuracy circle is indoors.

It is temporary: 45 seconds, counted again from the first reading indoors, kept 30 seconds longer by each
reading well indoors, 150 seconds at most. It is lifted at once by a reading more than 5 m beyond that
reach, which is someone walking away. Someone who stays beside the wall keeps it until the time runs out.
For a minute after it is lifted, only a reading at least 5 m indoors brings it back, and for five minutes
after a visit, walking up to the wall is not taken for arriving. Mosques marked for stronger evidence
never get temporary silence.

**Silence ends** when the readings follow the visitor out: an indoor reading, then readings outside that
move like a walk (4 m or more apart, never a leap), the latest clear of the wall by half its radius,
and the visitor at least 15 m from where a reading of the last minute and a half placed them indoors.
An unseen crossing needs three such readings in a row. A hall narrower than the readings' error needs
the latest clear by its whole radius. Standing clear for 20 seconds, or beyond the radius for 45,
still ends the visit as before.

**A mistaken release is undone** by a reading back at the visitor's place, or beside their last indoor
reading, within two minutes. After the nominal end of the prayer the monitor stops with the visit and
nothing can be undone, so a release there waits for three readings beyond the wall.

**Precise readings** come every 2 seconds whenever they are requested. They are requested while the
phone moves near a mosque (for a minute after the last movement seen, from an allowance of five minutes
that refills at a quarter of the time), while silence is temporary, for two minutes when a settled
visitor moves, for half a minute after a release, and when the window opens on a visit confirmed
earlier. The phone's significant-motion sensor, which needs no permission, starts them when walking
begins. Balanced readings too coarse to place the phone for 45 seconds get a short precise look every
two minutes.

## Evidence

`RecordedWalkReplayTest` replays ten of the visits, cut to the stretch beside the building in an
invented metre grid, at five phases of balanced sampling, with and without the motion sensor. The
recordings stay out of the repository: even cut and moved, they show which way the walker comes and goes.
Without them the test is skipped. Replayed in full, against the committed detector:

| | Before | Now |
|---|---|---|
| Silent, counted from the first reading indoors | mean 12.6 s after, worst 46.6 s | median 4.8 s before, worst 4.1 s after |
| Still silent after leaving | mean 46.2 s, median 39.6 s, worst 114.3 s | mean 9.8 s, median 6.2 s, worst 35.0 s |
| Silent in the six sessions with no visit | none | none |
| Precise sampling per visit | 178 s | 194 s (235 s with the motion sensor) |
| Precise sampling per window with no visit | 121 s | 56 s |

Silence precedes the wall in ten of the eleven visits. The eleventh recording begins at the door, with
no approach to measure. The worst departure is a walk out along the inside of the wall, measured from the
first centre outside. From the last crossing it is 15 seconds.

The approach cue alone, tried on every recorded reading rather than the ones the monitor would have asked
for, fires ten times: once before each of those ten visits, 4 to 9 seconds ahead of the first reading
indoors, and never otherwise. Readings taken while the phone lay still moved its distance to the wall by
6 m at most, whatever radius they reported. The cue needs 8 m.

None of the six sessions without a visit passes the wall. Nobody recorded a walk past the mosque, so what
happens to a passer-by is shown only by the invented walks of `PavementVisitTest`.

## What the recordings cannot show

The development build's route recorder asks for a precise location every five seconds, so every balanced
reading in these walks is a satellite reading. The published app gets Wi-Fi or cell readings instead.
With every balanced reading widened to 60 m:

| | Before | Now, location only | Now, with the motion sensor |
|---|---|---|---|
| Visits silenced at all | 15 of 55 runs | 55 of 55 | 55 of 55 |
| Silent, counted from the first reading indoors | not meaningful | median 4.4 s before, worst 62 s after | median 4.8 s before, worst 40 s after |
| Released before the recording ends | not meaningful | 19 of 50 runs | 48 of 50 |
| Still silent after leaving, when released | not meaningful | median 47 s, worst 203 s | median 9 s, worst 203 s |
| Precise sampling per visit | 111 s | 253 s | 341 s |
| Precise sampling per window with no visit | 121 s | 135 s | 135 s |

The recordings end one to three minutes after the walk out. Without the motion sensor, a visitor whose
balanced readings are that coarse is found to have left only by a short precise look, taken every two
minutes. So the published behaviour depends on the motion sensor firing when a walk begins, and finding
the visits it used to miss costs two to three times the precise sampling. Both are untested in the field. The route recorder also kept the satellite receiver warm, so no recording shows the first
readings of a receiver that has just been switched on, which wander more. The development build now
records each sensor signal, and its walk screen can turn the route recorder off for a walk that shows the
monitor as its users have it.

## Known limits

- Someone who walks up to within 10 m of the wall and does not go in is silenced until they walk away,
  and for 45 seconds if they stay beside it. Five of the sixteen design walks at one catalogue mosque now
  end that way: next door, at the door, along the frontage. The 1% target for outside controls in the
  reliability plan does not hold for them. Someone living or working that close can mark the mosque for
  stronger evidence, the switch that waits for a confirmed stop indoors.
- Someone who lingers at the door after leaving can be taken for a visitor again by one reading that lands
  back indoors beside the last one. They stay silenced until they walk on.
- A phone parked outside every wake circle still waits for Android's geofence, which can take minutes.
- A visitor seated within a few metres of a wall, with readings biased outwards, can be released early.
  The readings must first show a walk of 15 m.
- One phone, one mosque, one walker.
