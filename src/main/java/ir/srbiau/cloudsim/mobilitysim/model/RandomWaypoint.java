package ir.srbiau.cloudsim.mobilitysim.model;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/** Moves users toward random destinations when the broker advances simulation time. */
public class RandomWaypoint {
    public static final double AREA_WIDTH = 1000.0;
    public static final double AREA_HEIGHT = 1000.0;
    public static final double MIN_SPEED = 1.0;
    public static final double MAX_SPEED = 3.0;
    public static final double PAUSE_TIME = 2.0;
    public static final double UPDATE_INTERVAL = 1.0;

    private final List<User> users;
    private final Random random;
    private final double width;
    private final double height;
    private final double minSpeed;
    private final double maxSpeed;
    private final double pauseTime;
    private final Map<User, Waypoint> waypoints = new HashMap<>();
    private double lastUpdateTime;

    public RandomWaypoint(List<User> users, long seed) {
        this(users, seed, AREA_WIDTH, AREA_HEIGHT, MIN_SPEED, MAX_SPEED, PAUSE_TIME);
    }

    public RandomWaypoint(List<User> users, long seed, double width, double height,
                          double minSpeed, double maxSpeed, double pauseTime) {
        if (width <= 0 || height <= 0 || minSpeed <= 0 || maxSpeed < minSpeed || pauseTime < 0) {
            throw new IllegalArgumentException("Invalid Random Waypoint parameters");
        }
        this.users = List.copyOf(users);
        this.random = new Random(seed);
        this.width = width;
        this.height = height;
        this.minSpeed = minSpeed;
        this.maxSpeed = maxSpeed;
        this.pauseTime = pauseTime;
        for (User user : users) {
            if (user.getX() < 0 || user.getX() >= width || user.getY() < 0 || user.getY() >= height) {
                throw new IllegalArgumentException("Initial user position is outside the area");
            }
            waypoints.put(user, nextWaypoint());
        }
    }

    public void update(double simulationTime) {
        double elapsed = simulationTime - lastUpdateTime;
        if (elapsed <= 0) {
            return;
        }
        for (User user : users) {
            Waypoint waypoint = waypoints.get(user);
            if (waypoint.pauseRemaining > 0) {
                waypoint.pauseRemaining = Math.max(0, waypoint.pauseRemaining - elapsed);
                continue;
            }
            double dx = waypoint.x - user.getX();
            double dy = waypoint.y - user.getY();
            double distance = Math.hypot(dx, dy);
            double travel = waypoint.speed * elapsed;
            if (distance <= travel) {
                user.setX(waypoint.x);
                user.setY(waypoint.y);
                Waypoint next = nextWaypoint();
                next.pauseRemaining = pauseTime;
                waypoints.put(user, next);
            } else {
                user.setX(user.getX() + dx * travel / distance);
                user.setY(user.getY() + dy * travel / distance);
            }
        }
        lastUpdateTime = simulationTime;
    }

    private Waypoint nextWaypoint() {
        return new Waypoint(random.nextDouble() * width, random.nextDouble() * height,
                minSpeed + random.nextDouble() * (maxSpeed - minSpeed));
    }

    private static class Waypoint {
        final double x;
        final double y;
        final double speed;
        double pauseRemaining;

        Waypoint(double x, double y, double speed) {
            this.x = x;
            this.y = y;
            this.speed = speed;
        }
    }
}
