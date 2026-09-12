# Mobility implementation report

## Files changed

- `dto/ResourceRequestDto.java`: accepts one optional `scenarioSeed` (default `2023L`).
- `model/User.java`, `model/VmMobility.java`, `model/CloudletMobility.java`: replace constructor `Math.random()` coordinates with deterministic `Random` draws; existing constructors remain usable. VM coordinates remain final.
- `workload/WorkloadGenerator.java`: adds `generateUsers(long scenarioSeed)` for seeded user positions. Its existing workload `Random(randomSeed)` and generation algorithm are unchanged.
- `service/MobilitySimService.java`: passes the seed to user/VM location generation and installs one mobility model on the broker.
- `service/WorkflowDatacenterBroker.java`: schedules user-position updates at CloudSim time intervals, then cancels the pending update when execution finishes.
- `src/test/.../service/MobilitySimServiceTest.java`: verifies all three existing algorithms complete and user position changes during a run.

## Files added

- `src/main/java/ir/srbiau/cloudsim/mobilitysim/model/RandomWaypoint.java`: small seeded user movement model.
- `src/test/java/ir/srbiau/cloudsim/mobilitysim/model/RandomWaypointTest.java`: initial-location replay, trajectory replay, movement, and area-bound checks.
- This report.

## Exact behavior and defaults

Users start at seeded positions and travel in straight lines toward seeded random waypoints; a new waypoint and speed are chosen on arrival, followed by a pause. The default area is **1000 × 1000 coordinate units**, speed **1–3 units/s**, pause **2 s**, and broker update interval **1 s**. `scenarioSeed` defaults to **2023** when absent. A dedicated seeded stream produces user positions, a separate stream produces stationary VM positions, and another produces waypoints; the workload's existing random stream remains unchanged. Cloudlet coordinates are deterministic by cloudlet ID and remain unused by scheduling.

`WorkflowDatacenterBroker.submitCloudlets` schedules the first mobility event one simulation second later. Each event calls `RandomWaypoint.update(CloudSim.clock())` and schedules the next event while tasks remain. The user's x/y therefore change at simulation time greater than zero. The broker cancels a pending tick on completion so it cannot reach a stopped CloudSim entity.

## Tests and limits

`mvn test -q` passed: **9 tests**, including the new `RandomWaypointTest` and the existing three-algorithm service test with a movement assertion. `git diff --check` found no whitespace errors.

Nearest VM still selects once before simulation; Round Robin and SDMS are unchanged. No dynamic reassignment, VM movement, clustering, migration, energy, or physical network model was added. The web form does not expose the optional seed; API callers can send `scenarioSeed`, while the form uses the default.
