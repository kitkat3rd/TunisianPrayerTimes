# Mosque arrival and departure: faster decisions (2026-11-29)

This note replaces the arrival cue, the departure rules and the sampling rules of
`MOSQUE_SILENCING_ADAPTIVE_PLAN_2026-11-25.html`, and its rule for how long a visit lasts without good
readings. The rules that confirm a visit (a stop indoors, a measured walk in, a stop at the edge) remain,
with two added for readings that cannot tell. Detector version in reports: 4. Version 2 was this note
without the section on such readings. Version 3 found a phone indoors only by readings well inside the
outline, and used the motion sensor only to start precise readings.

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

A reading indoors counts as a walk in when the phone was outside within the last five minutes. Walking up
to the wall is still a matter of the last minute.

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

**The motion sensor is also evidence.** It stays armed throughout a visit. A reading can be wrong and
claim to be accurate, and nothing in the readings tells that from a visitor who left unseen. A sensor that
has stayed silent does: nobody walked. So when readings stand clear of the mosque while the sensor has
been armed since before the last reading that still allowed it, and has not fired, the release waits. It
waits three minutes at most, because a sensor can miss a walk, and only on a phone where the sensor has
fired at least once during the same observation. A walk out that the readings follow step by step needs
no word from the sensor.

## Readings that cannot tell

Indoors a phone seldom knows where it is. Its readings grow vague, land beside a wall, or land across the
street. The earlier rules asked for proof at each step: a reading with its whole accuracy circle indoors to
confirm a visit that was not seen walking in, another within 30 seconds to honour the visit when the
silence period opened, and another every 15 minutes to keep it. A seat within a few metres of a wall, or a
hall narrower than the circle, never gives one. So a vague reading counted as absence. Now it counts as
what it is, no information, and three things follow.

**Seen walking in, not seen leaving, is a visit.** After a measured walk in, one accurate reading well
indoors (8 m or better, at least 3 m and half its radius inside) marks where the visitor was seen. So does
any reading with its whole circle indoors. If over the next 25 seconds, and at least three readings, none
rules out that they stayed there, the visit is confirmed. A reading rules it out when its circle no longer
reaches the outline, when it is accurate and more than 3 m beyond the wall, or when it is too far from the
place for the two circles to meet. A leap no walker could make is skipped.

**Found indoors, again and again, is a visit.** Monitoring can start on a phone already inside: early for
Friday prayer, or staying on between two prayers. Beside a wall, or in a small hall, no reading is sure of
it. During the hours of prayer a phone whose best guess stays inside the mosque is taken to be there: four
readings centred indoors, 20 seconds apart, within three minutes, at one place. One centre beyond the wall
in between and the count starts again, which keeps a neighbour's stray readings from adding up. This turns
one of the sixteen design walks around, the indoor start with poor accuracy, which the earlier plan kept
audible. Mosques marked for stronger evidence get neither of these two rules.

**A visit lasts until readings rule it out.** It ends on a departure, at the end of the period, or after
15 minutes in which no reading's circle reached the mosque. When the silence period opens on a visit
confirmed earlier, a reading of the last 30 seconds that does not rule it out is enough. Past the scheduled
end the schedule no longer argues that the prayer is still on, so the visit then needs such a reading
every 5 minutes, no vaguer than 100 m. The earlier plan held that poor readings across the street cannot
keep renewing a visit. Within the scheduled period they now can, because the same rule was ending visits
of people who were still at prayer.

Simulated visits, one reading a second, offered to the engine as the location service would
(`MosqueUncertainReadingsTest`):

| Situation | Version 2 | Now |
|---|---|---|
| Seated 4 m from a wall for half an hour, readings accurate to 5 m | audible after 15 minutes | silent throughout |
| The same seat, arriving 5 minutes before the silence period opens | never silenced | silent from the opening |
| Seated mid-hall, then readings of radius 25 m or 50 m | audible after 15 minutes | silent throughout |
| Seated mid-hall, then readings of radius 150 m | audible after 5 minutes | silent throughout |
| A hall 12 m deep, readings of radius 12 m or 20 m | audible after 15 minutes | silent throughout |
| Confirmed, then readings 15 m beyond the wall whose circle reaches it, for 25 minutes | audible after 15 minutes | silent throughout |
| Good readings for 4 to 7 m past the door, then wide circles centred across the street | 45 seconds of silence | a visit |
| Coarse balanced readings, no motion sensor, the walk in falls between two looks, seat beside a wall or in a small hall | never silenced in 7 of 16 cases | silenced in all 16, at worst 44 seconds after the wall |
| Already indoors when monitoring starts, beside a wall or in a small hall, readings of radius 5 m to 25 m | never silenced | silenced after about a minute |
| Confirmed, then readings 15 m beyond the wall that claim 5 m accuracy, on a phone whose motion sensor has been heard | released after 30 to 55 seconds | silent throughout, for up to 3 minutes of such readings |

Unchanged, and still wrong for the visitor:

| Situation | Version 2 and now |
|---|---|
| Readings go wide at the door itself, before any lands well indoors | 45 seconds of silence, as for someone who went into the house opposite |
| Already indoors when monitoring starts, with every reading vaguer than 30 m | never silenced |
| Confirmed, then readings 15 m beyond the wall that claim 5 m accuracy, without a motion sensor that has been heard | released after 30 to 55 seconds, silent again 15 to 25 seconds after they return |

The recorded walks replay as before where balanced readings are satellite readings. With balanced readings
widened to 60 m and no motion sensor, silence now starts 4.4 seconds after the first reading indoors on
average, where it was 6.3.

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
the visits it used to miss costs two to three times the precise sampling. Both are untested in the field.
The route recorder also kept the satellite receiver warm, so no recording shows the first readings of a
receiver that has just been switched on, which wander more. The development build now records each sensor
signal, and its walk screen can turn the route recorder off for a walk that shows the monitor as its users
have it.

The recorded mosque is large and its visitor sits some 20 m from the nearest wall. Of 2,208 readings taken
indoors, none landed more than 2 m outside the outline. Small halls, seats beside walls and readings across
the street are covered by simulation only.

## Known limits

- Someone who walks up to within 10 m of the wall and does not go in is silenced until they walk away,
  and for 45 seconds if they stay beside it. Five of the sixteen design walks at one catalogue mosque now
  end that way: next door, at the door, along the frontage. The 1% target for outside controls in the
  reliability plan does not hold for them. Someone living or working that close can mark the mosque for
  stronger evidence, the switch that waits for a confirmed stop indoors.
- Someone who lingers at the door after leaving can be taken for a visitor again by one reading that lands
  back indoors beside the last one. They stay silenced until they walk on.
- A visitor who leaves unseen and stays where readings cannot rule the mosque out, in the house opposite
  with a wide accuracy circle, stays silenced until the scheduled end. Version 2 gave up after 15 minutes.
- A neighbour within a few metres of the wall is more easily taken for a visitor: by walking home and
  getting one accurate reading well inside the mosque before the readings grow vague, or by readings whose
  centres rest inside the outline for a minute. The switch for stronger evidence turns both rules off.
  At worst such a neighbour is silenced through the scheduled periods, as the schedule alone would do.
- The motion sensor's silence is trusted on little evidence. Whether it fires every time a visitor walks
  out is untested in the field. If it fires on the way in and misses the way out, a departure the readings
  did not follow is released up to three minutes late. The recordings hold the step detector instead, which
  needs a permission the app does not ask for: in 113 minutes of prayer it saw no walking, and it saw a
  burst of steps 20 to 42 seconds before the first reading outside on every departure.
- A reading that is wrong and claims to be accurate is still believed on a phone without the sensor, after
  three minutes of such readings, and when it describes a walk rather than a leap.
- A phone parked outside every wake circle still waits for Android's geofence, which can take minutes.
- A visitor seated within a few metres of a wall, with readings biased outwards, can be released early.
  The readings must first show a walk of 15 m.
- One phone, one mosque, one walker.
