package ir.srbiau.cloudsim.mobilitysim.model;

import org.cloudbus.cloudsim.CloudletScheduler;
import org.cloudbus.cloudsim.Vm;
import java.util.Random;

public class VmMobility extends Vm {

    private final double x;
    private final double y;

    public VmMobility(int id, int userId, double mips, int numberOfPes, int ram, long bw, long size, String vmm, CloudletScheduler cloudletScheduler) {
        this(id, userId, mips, numberOfPes, ram, bw, size, vmm, cloudletScheduler, new Random(2023L + id));
    }

    public VmMobility(int id, int userId, double mips, int numberOfPes, int ram, long bw, long size, String vmm,
                      CloudletScheduler cloudletScheduler, Random positions) {
        super(id, userId, mips, numberOfPes, ram, bw, size, vmm, cloudletScheduler);
        this.x = positions.nextDouble() * 1000;
        this.y = positions.nextDouble() * 1000;
    }

    public double getX() {
        return x;
    }

    public double getY() {
        return y;
    }

    @Override
    public String toString() {
        return "VmMobility{" +
               "x=" + x +
               ", y=" + y +
               '}';
    }
}
