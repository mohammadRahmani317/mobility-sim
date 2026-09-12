package ir.srbiau.cloudsim.mobilitysim.model;

import org.cloudbus.cloudsim.CloudletSchedulerSpaceShared;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RandomWaypointTest {
    @Test
    void sameSeedReplaysInitialPositionsAndMovement() {
        User first = new User(0, UserLevel.EASY, "first", new Random(42L));
        User second = new User(0, UserLevel.EASY, "second", new Random(42L));
        VmMobility vm1 = vm(new Random(42L));
        VmMobility vm2 = vm(new Random(42L));
        assertEquals(first.getX(), second.getX());
        assertEquals(first.getY(), second.getY());
        assertEquals(vm1.getX(), vm2.getX());
        assertEquals(vm1.getY(), vm2.getY());

        RandomWaypoint path1 = new RandomWaypoint(List.of(first), 42L);
        RandomWaypoint path2 = new RandomWaypoint(List.of(second), 42L);
        double initialX = first.getX();
        double initialY = first.getY();
        for (int time = 1; time <= 1000; time++) {
            path1.update(time);
            path2.update(time);
            assertEquals(first.getX(), second.getX());
            assertEquals(first.getY(), second.getY());
            assertTrue(first.getX() >= 0 && first.getX() < RandomWaypoint.AREA_WIDTH);
            assertTrue(first.getY() >= 0 && first.getY() < RandomWaypoint.AREA_HEIGHT);
        }
        assertTrue(first.getX() != initialX || first.getY() != initialY);
    }

    private VmMobility vm(Random positions) {
        return new VmMobility(0, 1, 1000, 1, 2048, 1000, 10_000, "Xen",
                new CloudletSchedulerSpaceShared(), positions);
    }
}
