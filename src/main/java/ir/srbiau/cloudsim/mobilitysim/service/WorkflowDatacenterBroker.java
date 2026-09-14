package ir.srbiau.cloudsim.mobilitysim.service;

import ir.srbiau.cloudsim.mobilitysim.model.CloudletMobility;
import ir.srbiau.cloudsim.mobilitysim.model.RandomWaypoint;
import ir.srbiau.cloudsim.mobilitysim.model.User;
import ir.srbiau.cloudsim.mobilitysim.model.VmMobility;
import ir.srbiau.cloudsim.mobilitysim.scheduling.SdmsSchedulingStrategy;
import org.cloudbus.cloudsim.DatacenterBroker;
import org.cloudbus.cloudsim.core.CloudActionTags;
import org.cloudbus.cloudsim.core.CloudSim;
import org.cloudbus.cloudsim.core.SimEvent;
import org.cloudbus.cloudsim.core.predicates.PredicateType;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Minimal broker extension that turns the model's parent list into real CloudSim
 * execution constraints. It intentionally leaves VM creation and cloudlet execution
 * to the standard CloudSim broker/datacenter implementation.
 */
public class WorkflowDatacenterBroker extends DatacenterBroker {
    private final Set<CloudletMobility> completed = new HashSet<>();
    private final Set<CloudletMobility> released = new HashSet<>();
    private int expectedCloudlets;
    private RandomWaypoint mobility;
    private User mobilityUser0;
    private boolean mobilityStarted;
    private boolean logged10;
    private boolean logged20;
    private boolean logged30;

    public WorkflowDatacenterBroker(String name) throws Exception {
        super(name);
    }

    public void setExpectedCloudlets(int expectedCloudlets) {
        this.expectedCloudlets = expectedCloudlets;
    }

    public void setMobility(RandomWaypoint mobility, User user0) {
        this.mobility = mobility;
        this.mobilityUser0 = user0;
        System.out.printf(java.util.Locale.US, "[MOBILITY] t=0 sec   User-0: x=%.2f, y=%.2f%n",
                user0.getX(), user0.getY());
    }

    @Override
    protected void submitCloudlets() {
        if (mobility != null && !mobilityStarted) {
            mobilityStarted = true;
            schedule(getId(), RandomWaypoint.UPDATE_INTERVAL, CloudActionTags.VM_BROKER_EVENT, Boolean.TRUE);
        }
        releaseReadyCloudlets();
    }

    @Override
    protected void processCloudletReturn(SimEvent event) {
        CloudletMobility cloudlet = (CloudletMobility) event.getData();
        getCloudletReceivedList().add(cloudlet);
        completed.add(cloudlet);
        cloudletsSubmitted--;

        if (getCloudletReceivedList().size() == expectedCloudlets) {
            // Remove the next mobility tick before CloudSim shuts this broker down.
            CloudSim.cancelAll(getId(), new PredicateType(CloudActionTags.VM_BROKER_EVENT));
            clearDatacenters();
            finishExecution();
            return;
        }
        releaseReadyCloudlets();
    }

    @Override
    protected void processOtherEvent(SimEvent event) {
        if (event.getTag() == CloudActionTags.VM_BROKER_EVENT && Boolean.TRUE.equals(event.getData())) {
            mobility.update(CloudSim.clock());
            double currentTime = CloudSim.clock();
            if (!logged10 && currentTime >= 10) {
                System.out.printf(java.util.Locale.US, "[MOBILITY] t=%.2f sec User-0: x=%.2f, y=%.2f%n",
                        currentTime, mobilityUser0.getX(), mobilityUser0.getY());
                logged10 = true;
            }
            if (!logged20 && currentTime >= 20) {
                System.out.printf(java.util.Locale.US, "[MOBILITY] t=%.2f sec User-0: x=%.2f, y=%.2f%n",
                        currentTime, mobilityUser0.getX(), mobilityUser0.getY());
                logged20 = true;
            }
            if (!logged30 && currentTime >= 30) {
                System.out.printf(java.util.Locale.US, "[MOBILITY] t=%.2f sec User-0: x=%.2f, y=%.2f%n",
                        currentTime, mobilityUser0.getX(), mobilityUser0.getY());
                logged30 = true;
            }
            if (getCloudletReceivedList().size() < expectedCloudlets) {
                schedule(getId(), RandomWaypoint.UPDATE_INTERVAL, CloudActionTags.VM_BROKER_EVENT, Boolean.TRUE);
            }
            return;
        }
        if (event.getTag() == CloudActionTags.VM_BROKER_EVENT
                && event.getData() instanceof CloudletMobility cloudlet) {
            submitOne(cloudlet);
            return;
        }
        super.processOtherEvent(event);
    }

    private void releaseReadyCloudlets() {
        List<CloudletMobility> waiting = new ArrayList<>(this.<CloudletMobility>getCloudletList());
        for (CloudletMobility task : waiting) {
            if (!released.contains(task) && completed.containsAll(task.getParents())) {
                released.add(task);
                getCloudletList().remove(task);
                double delay = communicationDelay(task);
                if (delay > 0) {
                    schedule(getId(), delay, CloudActionTags.VM_BROKER_EVENT, task);
                } else {
                    submitOne(task);
                }
            }
        }
    }

    private void submitOne(CloudletMobility task) {
        // Isolate one ready task because the standard method submits every item in its list.
        List<CloudletMobility> stillWaiting = new ArrayList<>(this.<CloudletMobility>getCloudletList());
        getCloudletList().clear();
        getCloudletList().add(task);
        super.submitCloudlets();
        getCloudletList().addAll(stillWaiting);
    }

    private double communicationDelay(CloudletMobility child) {
        double readyAt = CloudSim.clock();
        for (CloudletMobility parent : child.getParents()) {
            if (parent.getGuestId() == child.getGuestId()) {
                continue;
            }
            VmMobility parentVm = findVm(parent.getGuestId());
            VmMobility childVm = findVm(child.getGuestId());
            User workflow = child.getUser();
            double transferFinish = parent.getExecFinishTime()
                    + SdmsSchedulingStrategy.communicationTime(
                    workflow, parent, child, parentVm, childVm);
            readyAt = Math.max(readyAt, transferFinish);
        }
        return Math.max(0.0, readyAt - CloudSim.clock());
    }

    private VmMobility findVm(int vmId) {
        return this.<VmMobility>getGuestList().stream()
                .filter(vm -> vm.getId() == vmId)
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Assigned VM " + vmId + " is unavailable"));
    }
}
