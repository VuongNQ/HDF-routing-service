package dev.drs.routing;

import java.util.*;
import java.time.LocalDate;

/** Provider-neutral contract. Seconds since local midnight, meters, WGS84. No customer PII. */
public final class Model {
    private Model() {}
    public static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }
    public record Point(double lat, double lon) {
        public Point { require(Double.isFinite(lat) && Double.isFinite(lon) && Math.abs(lat)<=90 && Math.abs(lon)<=180, "Invalid coordinates"); }
    }
    public enum Mode { AUTO, MOTORCYCLE, MOTOR_SCOOTER }
    public enum Profile {
        TIME(10,0,120_000,0), DISTANCE(1,2,120_000,0), COVERAGE(4,0,250_000,0),
        URBAN(8,0,160_000,3000), RURAL(3,1,160_000,3000), BALANCED(5,1,160_000,3000);
        final long timeWeight, distanceWeight, visitPenalty, priorityWeight;
        Profile(long t,long d,long p,long w){timeWeight=t;distanceWeight=d;visitPenalty=p;priorityWeight=w;}
        long arc(long seconds,long meters){return timeWeight*seconds+distanceWeight*meters;}
        long penalty(Task task){return visitPenalty+priorityWeight*task.priority();}
    }
    public record Window(int start, int end) {
        public Window { require(start>=0 && end<=86400 && start<end,"Invalid local time window"); }
    }
    public record Task(String id, Point location, boolean eligible, boolean locationVerified,
                       boolean mandatory, int priority, int serviceSeconds, Window window) {
        public Task {
            require(id!=null && id.matches("[A-Za-z0-9_-]{1,64}"),"Invalid task ID");
            require(location!=null && window!=null,"Task location and window required");
            require(priority>=0 && priority<=100,"Priority must be 0..100");
            require(serviceSeconds>0 && serviceSeconds<=window.end-window.start,"Service must fit within window");
        }
    }
    public record Rest(Point location, Window window, int seconds) {
        public Rest { require(location!=null && window!=null && seconds>0 && seconds<=window.end-window.start,"Invalid required rest stop"); }
    }
    public record PlanRequest(LocalDate planningDate, Point start, Point end, Window shift, Rest rest,
                              Mode mode, Profile profile, int maxVisits, int solveSeconds, List<Task> tasks) {
        public PlanRequest {
            require(planningDate!=null && start!=null && end!=null && shift!=null && rest!=null && mode!=null && profile!=null && tasks!=null,"Missing plan fields");
            require(maxVisits>=0 && maxVisits<=60 && solveSeconds>=1 && solveSeconds<=10 && tasks.size()<=60,"Plan bounds exceeded");
            require(rest.window.start>=shift.start && rest.window.end<=shift.end,"Rest is outside shift");
            Set<String> ids=new HashSet<>();
            for(Task t:tasks) require(t!=null && ids.add(t.id),"Duplicate or null task");
            tasks=List.copyOf(tasks);
        }
    }
    public record PointsRequest(List<Point> points, Mode mode) {
        public PointsRequest {require(points!=null && points.size()>=2 && points.size()<=63 && mode!=null && points.stream().allMatch(Objects::nonNull),"2..63 valid points and mode required"); points=List.copyOf(points);}
    }
    public record Matrix(Long[][] seconds, Long[][] meters, String provider, String graphVersion) {
        public Matrix {
            require(seconds!=null && meters!=null && seconds.length==meters.length && seconds.length>0,"Invalid matrix dimensions");
            int n=seconds.length;
            for(int i=0;i<n;i++){
                require(seconds[i]!=null && meters[i]!=null && seconds[i].length==n && meters[i].length==n,"Invalid matrix row");
                for(int j=0;j<n;j++){
                    Long s=seconds[i][j], m=meters[i][j];
                    require((s==null)==(m==null),"Matrix arc values must both exist or both be null");
                    require(s==null || s>=0 && s<=1_000_000 && m>=0 && m<=100_000_000,"Invalid matrix cost");
                    if(i==j) require(Objects.equals(s,0L)&&Objects.equals(m,0L),"Matrix diagonal must be zero");
                }
            }
        }
    }
    public record Leg(long seconds,long meters,String encodedShape,int precision) {}
    public record Route(List<Leg> legs,long seconds,long meters,String provider,String graphVersion) {}
    public record Rejected(String taskId,String reason) {}
    public record Stop(String kind,String taskId,Point location,int arrival,int departure) {}
    public record Metrics(int candidates,int scheduled,int rejected,long travelSeconds,long distanceMeters,
                          long serviceSeconds,long restSeconds,long waitingSeconds,int endAt,long objectiveCost) {}
    public record PlanResult(String status,String method,String profile,String provider,String graphVersion,
                             List<Stop> stops,List<Rejected> unscheduled,Metrics metrics,Route route,
                             boolean routeNeedsReview,long elapsedMillis) {}
}
