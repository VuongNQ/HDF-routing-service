package dev.drs.routing;

import java.util.*;
import static dev.drs.routing.Model.*;

public final class PlanningService {
    private final RoutingProvider provider;
    public PlanningService(RoutingProvider provider){this.provider=provider;}
    public PlanResult plan(PlanRequest request,boolean baseline,boolean includeRoute){
        long started=System.nanoTime();PlanningProblem p=new PlanningProblem(request,provider);
        Optional<List<Integer>> order=baseline?new GreedyPlanner().solve(p):new OrToolsPlanner().solve(p);
        String method=baseline?"GREEDY_INSERTION":"OR_TOOLS";
        if(order.isEmpty()){
            List<Rejected> rejected=new ArrayList<>(p.excluded);Set<String> excluded=new HashSet<>();for(Rejected r:rejected)excluded.add(r.taskId());
            for(Task t:request.tasks())if(!excluded.contains(t.id()))rejected.add(new Rejected(t.id(),"NO_FEASIBLE_PLAN_FOUND"));
            return new PlanResult(p.blocked?"BLOCKED_BY_VALIDATION":"NO_SOLUTION_FOUND",method,request.profile().name(),p.matrix.provider(),p.matrix.graphVersion(),List.of(),rejected,null,null,false,elapsed(started));
        }
        var checked=p.evaluate(order.get(),true).orElseThrow(()->new IllegalStateException("Solver produced invalid plan"));
        Route route=null;boolean review=false;
        if(includeRoute){
            try {
                route=provider.route(checked.stops().stream().map(Stop::location).toList(),request.mode());
                review=!p.matrix.graphVersion().equals(route.graphVersion()) || route.legs().size()!=checked.stops().size()-1;
                // Recheck each leg (and downstream appointment arrivals) when route costs differ from matrix.
                long time=request.shift().start();
                if(!review)for(int i=1;i<checked.stops().size();i++){
                    int node=order.get().get(i);time=Math.max(time+route.legs().get(i-1).seconds(),p.earliest(node));
                    if(time>p.latest(node)){review=true;break;}time+=p.nodes.get(node).service();
                }
            } catch(ValhallaRouting.UpstreamException ex){review=true;}
        }
        return new PlanResult(review?"REVIEW_REQUIRED":"FEASIBLE",method,request.profile().name(),p.matrix.provider(),p.matrix.graphVersion(),checked.stops(),checked.unscheduled(),checked.metrics(),route,review,elapsed(started));
    }
    private long elapsed(long started){return (System.nanoTime()-started)/1_000_000;}
}
