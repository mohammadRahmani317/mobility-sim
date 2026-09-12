# Mobility code summary

`mobility-changes.patch` is the exact output of `git diff -- src/main src/test`. Git omits untracked files, so review [RandomWaypoint.java](../src/main/java/ir/srbiau/cloudsim/mobilitysim/model/RandomWaypoint.java) and [RandomWaypointTest.java](../src/test/java/ir/srbiau/cloudsim/mobilitysim/model/RandomWaypointTest.java) separately.

| Production file | Methods changed/added | Why; existing behavior changed? |
| --- | --- | --- |
| `model/RandomWaypoint.java` **(added)** | Two constructors, `update`, `nextWaypoint` | Keeps seeded per-user destination, speed, and pause state; advances x/y by elapsed simulation time. New behavior only. Defaults: 1000×1000 area, speed 1–3, pause 2 s, update every 1 s. |
| `service/WorkflowDatacenterBroker.java` | `setMobility`, `submitCloudlets`, `processOtherEvent`, `processCloudletReturn` | Starts recurring CloudSim broker events; each calls `update(CloudSim.clock())`; cancels pending tick at completion. Existing DAG release remains; broker now also moves users. |
| `service/MobilitySimService.java` | `run`, `createVms` | Passes one scenario seed to user/VM positions and waypoint model. Existing scheduling selection remains; simulation now has moving users. |
| `model/User.java` | Two constructors | Replaces uncontrolled initial x/y with seeded `Random`; existing setters unchanged. Initial positions now repeat for the same seed. |
| `model/VmMobility.java` | Two constructors | Replaces uncontrolled x/y with seeded `Random`. VMs remain stationary; initial positions now repeat. |
| `model/CloudletMobility.java` | Constructor | Replaces `Math.random()` x/y with an ID-seeded `Random`. Coordinates remain unused in scheduling; only their repeatability changed. |
| `dto/ResourceRequestDto.java` | Record component, four-argument constructor, `selectedScenarioSeed` | Adds optional `scenarioSeed`, default 2023, while retaining old constructor calls. Requests without a seed now use a fixed spatial scenario. |
| `workload/WorkloadGenerator.java` | `generateUsers()`, `generateUsers(long)`, `generateUserLevelUsers` | Uses a separate seeded stream for initial user positions. Workload count, lengths, DAG, and existing workload random stream are unchanged. |

No scheduling algorithm was modified or made mobility-aware. The patch includes the tracked test change; the new focused test is the untracked file linked above.
