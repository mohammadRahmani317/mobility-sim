# 1. Current SDMS flow

`WorkloadGenerator.generateUsers/generateCloudlets/createDag` creates seeded synthetic users, one DAG per `User`, with `CloudletMobility` tasks, parent lists and `WorkflowEdge` data sizes; it sets a deadline to 2.5 × serial length at 1000 MIPS. `MobilitySimService.run` creates CloudSim VMs and calls `SdmsSchedulingStrategy.assignCloudletsToVms` **before** simulation starts. For each workflow, `scheduleWorkflow` calculates priorities, extracts one path, orders tasks without violating parents, searches VM assignments, ranks feasible candidates and binds the chosen VM IDs through `applySchedule`. If none is found, that workflow is marked failed and not submitted. `WorkflowDatacenterBroker.submitCloudlets/processCloudletReturn` then releases tasks as dependencies finish; CloudSim executes them. `VmSchedulingStrategy.assignCloudletsToVms` is only the assignment interface. This is an offline VM-based **adaptation of the paper's scheduling portion**, not its full cluster-based distributed method. [Hajvali et al., scheduling algorithm](https://link.springer.com/article/10.1186/s13677-023-00428-4).

# 2. Task priority

`TaskPriorityCalculator.calculatePriorities` computes each raw factor, `normalize` maps each factor to `(value − workflow minimum)/(workflow maximum − workflow minimum)` (or zero if all equal), and `calculatePriorities` sums five normalized factors with fixed weights `0.2`. The paper names five corresponding concepts, but its Eq. 14 is **not** this sum: notably its communication term includes successor PRT recursively. The following are project formulas, not direct implementations of the paper's equations. [Paper, Eqs. 6–14](https://link.springer.com/article/10.1186/s13677-023-00428-4).

| Factor in `calculatePriorities` | Exact code meaning | Paper relationship |
| --- | --- | --- |
| `communication` | Sum of MB on **incoming and outgoing** workflow edges incident to the task (`User.getWorkflowEdges`). | Communication cost is a paper factor; incident-edge sum replaces Eq. 14's normalized successor communication **plus successor PRT**. Assumption. |
| `pressure` | `(task total length / fastest VM total MIPS) / max(deadline − parent-only earliest start on that fastest VM, 1e−9)`. | Time pressure is a paper factor; this deadline-ratio proxy differs from paper TPS Eq. 8, which uses estimated starts and current time. Assumption. |
| `successorCount` | Number of **immediate** successors built by `successors`. | Directly matches the paper's number-of-successors concept; normalization/weight are project choices. |
| `execution` | Mean of `task total length / vm total MIPS` over PE-compatible VMs; large fallback if none. | Execution-cost concept and length/power form follow paper Eq. 6; averaging **per-VM durations** rather than dividing by average computing power of matching resources is an adaptation. |
| `availability` | Compatible VM count / total VM count, with compatibility defined only by PE count. | Proxy for the paper's source request rate; no requested resource types, request counts, or cluster averages are modeled. Assumption, **not** Eq. 12/13. |

`WorkloadGenerator.assignPriority` also sets an integer priority by descending task length; SDMS uses `CloudletMobility.sdmsPriority` from `TaskPriorityCalculator`, **not** that integer priority.

# 3. Critical path

`CriticalPathExtractor.extract/bestFrom` builds successors from parents, uses memoized DFS to score each task plus its best child path, rejects cycles, and selects the root-to-leaf path with **maximum sum of SDMS priorities**. The paper explicitly selects the path with greatest PRT sum; memoized DFS is an equivalent implementation approach. Because this code's PRT differs from Eq. 14, the resulting path is a **project adaptation**, not necessarily the paper's path. It is not the longest execution-time path. `SdmsSchedulingStrategy.dependencySafePriorityOrder` then prioritizes path members among topologically ready tasks, breaking ties by descending PRT and ID; that ordering rule is project-specific. [Paper, critical-path phase](https://link.springer.com/article/10.1186/s13677-023-00428-4).

# 4. EST and EFT

In `SdmsSchedulingStrategy.search`, for task *t* on VM *v*, `EST(t,v) = max(vmAvailable[v], max over parents p of (EFT(p) + transfer(p,t) if parent VM differs, otherwise EFT(p)))`; `EFT(t,v) = EST(t,v) + task.getCloudletTotalLength()/v.getTotalMips()` (`executionTime`). For a root, parent maximum is absent and initial VM availability is zero. `communicationTime` computes `edge data MB × 8 / min(parent VM bw, child VM bw)` with bandwidth interpreted as Mbit/s, and assigns zero transfer for same-VM edges. `applySchedule` stores these as `predictedEst/predictedEft` in `CloudletMobility`. Parent readiness and EST/EFT are paper scheduling concepts; zero-time offline start, VM-queue estimate, bandwidth choice and same-VM zero delay are implementation assumptions. The paper's EST Eqs. 9–11 also distinguish scheduled parents' actual finish times/current time; this code does not do so during pre-run scheduling. [Paper, Eqs. 8–11](https://link.springer.com/article/10.1186/s13677-023-00428-4).

# 5. Candidate schedule generation

`SdmsSchedulingStrategy.scheduleWorkflow` sorts VMs by descending `getTotalMips`; `search` recursively tries each PE-compatible VM for each dependency-ordered task, tracking tentative assignment, start/finish and per-VM availability. It prunes a branch when **any** task's predicted EFT exceeds the workflow deadline, retains at most `MAX_SCHEDULE_CANDIDATES = 3000` complete feasible assignments **per workflow**, and stops exploring after the cap. It sorts retained candidates by ascending utility; `applySchedule` checks VM ID/PE compatibility and binds one, otherwise `scheduleWorkflow` marks failure. The paper calls for exhaustive schedule generation and deadline consideration, but its search is over selected clusters and has no stated 3000 cap. VM substitution, fastest-first traversal, this cap, and the shallow validity check in place of resource reservation are project decisions. The cap means the minimum is among **explored** candidates only. [Paper, scheduling and reservation phases](https://link.springer.com/article/10.1186/s13677-023-00428-4).

# 6. Utility calculation

`SdmsSchedulingStrategy.calculateUtility` returns

`U_code = candidateMakespan / referenceParallel + candidateSerialTime / referenceSerial` (with zero-baseline ratio set to zero by `ratio`).

Here `candidateMakespan` is the latest predicted EFT in the candidate; `candidateSerialTime` is the sum of task durations on their assigned VMs. `referenceSerial` sums all task durations on the single fastest VM. `referenceParallel` is the longest parent-constrained finish computed using that fastest VM's task durations **without VM contention**. `scheduleWorkflow` prefers smaller `U_code`. The paper supplies parallel/serial execution-time components and Eq. 20, but **Eq. 20 writes the most-powerful-resource terms in the numerators and selected-cluster terms in the denominators**. The Java code reverses those ratios and substitutes a fastest-VM reference for cluster terms. This is an intentional project slowdown score, **not the exact printed Eq. 20**; the paper's prose also describes minimum utility, making the printed direction difficult to interpret. Do not attribute `U_code` verbatim to Eq. 20. [Paper, Eq. 20 and Algorithm 3 discussion](https://link.springer.com/article/10.1186/s13677-023-00428-4).

# 7. DAG execution

`User.addWorkflowEdge` records the edge and inserts the source into the child's `CloudletMobility.parents`. `WorkflowDatacenterBroker.submitCloudlets/releaseReadyCloudlets` submits roots first and releases a child only after **all** parents are in `completed`. `processCloudletReturn` adds returned tasks to that set; `communicationDelay` waits until the latest parent actual finish plus cross-VM `SdmsSchedulingStrategy.communicationTime`, using a delayed broker event if necessary. Thus normal successful tasks obey parent completion and the same transfer formula at execution. A returned task is counted `completed` regardless of CloudSim success status, so failed-parent semantics are not guaranteed.

Actual starts/EFTs are **not guaranteed to equal** SDMS predictions: `search` resets VM availability to zero for each workflow, while CloudSim executes competing workflows on shared VMs and incurs VM creation/queue timing. The broker enforces a lower bound on child release, not the predicted start; `CloudletMobility.predictedEst/predictedEft` are not fed back into scheduling. Mobility events update user positions, but SDMS neither reads positions nor reschedules; this is consistent with keeping mobility as a separate simulator capability, not evidence of movement-aware SDMS. [Paper, dependency and actual/estimated timing discussion](https://link.springer.com/article/10.1186/s13677-023-00428-4).

# 8. Problems

**A. MUST FIX before Chapter 3:** No Java rewrite is inherently required **if Chapter 3 explicitly presents an adapted scheduler**. The prose/equations must distinguish the five proxy factors from paper Eq. 14, the reversed-ratio `U_code` from printed Eq. 20, the 3000-bound VM search from exhaustive cluster search, and binding from actual reservation (`TaskPriorityCalculator.calculatePriorities`, `SdmsSchedulingStrategy.search/calculateUtility/applySchedule`). If Chapter 3 instead claims exact equations or full paper SDMS, those claims must change or the implementation would need corresponding changes.

**B. SHOULD FIX before Chapter 4:** Add a focused actual-time DAG test for a multi-parent join and cross-VM edge, checking each child start against parent finish plus modeled delay (`WorkflowDatacenterBroker.releaseReadyCloudlets/communicationDelay`). Test predicted versus actual deadline outcomes under multiple workflows and report them separately; predictions omit inter-workflow contention (`SdmsSchedulingStrategy.search`, `MobilitySimService.createResult`). If failed CloudSim tasks are in experiment scope, prevent a failed parent's return from unlocking its children (`WorkflowDatacenterBroker.processCloudletReturn`). These are small correctness/interpretation checks, not reasons to redesign SDMS.

**C. Safe to keep as documented implementation assumptions:** Equal weights/min-max normalization and factor proxies (`TaskPriorityCalculator.calculatePriorities`); PRT-sum path with topological tie rule (`CriticalPathExtractor.extract`, `SdmsSchedulingStrategy.dependencySafePriorityOrder`); fastest-first bounded search and offline timing (`SdmsSchedulingStrategy.search`); ratio orientation as an explicitly renamed **project utility**, conditional on not claiming Eq. 20 exactly (`calculateUtility`); synthetic deadlines and MB/bandwidth delay (`WorkloadGenerator.generateCloudlets`, `communicationTime`). No distance factor, clustering, migration, or network simulator is needed for this scope.

# 9. Minimal required code changes

**None for Chapter 3's accurately labeled scheduling adaptation.** Required work is precise thesis wording, not a code modification. Conditional small changes before Chapter 4: in `src/test/java/.../service/`, add one CloudSim integration test of `WorkflowDatacenterBroker.releaseReadyCloudlets/communicationDelay` actual timing; if failed tasks are modeled, modify only `WorkflowDatacenterBroker.processCloudletReturn` to distinguish successful parents and terminate/mark blocked descendants consistently. No change is proposed to `SdmsSchedulingStrategy`, `TaskPriorityCalculator`, or `CriticalPathExtractor` merely to add mobility or cluster behavior.

# 10. Thesis claims

**SAFE TO WRITE IN THE THESIS**

- The simulator implements a **scheduling-only, VM-based adaptation** of Hajvali et al.: five-factor project PRT, maximum-PRT-sum path, DAG-aware estimated timing, bounded candidate enumeration, deadline pruning and project utility ranking (`TaskPriorityCalculator.calculatePriorities`, `CriticalPathExtractor.extract`, `SdmsSchedulingStrategy.search/calculateUtility`).
- `WorkflowDatacenterBroker.releaseReadyCloudlets/communicationDelay` enforces parent completion and a formula-based cross-VM delay for successful tasks; `MobilitySimService.createResult` checks actual completion/deadlines separately from SDMS predictions.
- User Random Waypoint mobility is a simulator feature; SDMS assignments are fixed before simulation (`MobilitySimService.run`, `SdmsSchedulingStrategy.assignCloudletsToVms`).

**MUST NOT WRITE IN THE THESIS**

- “We implement paper Eq. 14 or Eq. 20 exactly,” “we search all schedules,” or “we compute the conventional longest-duration critical path” (`TaskPriorityCalculator.calculatePriorities`, `SdmsSchedulingStrategy.search/calculateUtility`, `CriticalPathExtractor.bestFrom`).
- “SDMS guarantees actual deadlines,” “uses current movement/distance for VM choice,” or “reserves resources dynamically” (`SdmsSchedulingStrategy.search/applySchedule`, `WorkflowDatacenterBroker.processCloudletReturn`).
- “We implement clustering, resource discovery, fog/cluster selection, service migration, energy accounting, or a physical network” (none exists in `SdmsSchedulingStrategy`, `VmMobility`, or `WorkflowDatacenterBroker`; `communicationTime` is a delay formula only).
