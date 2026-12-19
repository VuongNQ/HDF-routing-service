package dev.drs.routing;

import com.google.ortools.Loader;
import com.google.ortools.constraintsolver.*;
import com.google.protobuf.Duration;
import java.util.*;

/** Single-vehicle prize-collecting VRPTW. Model uses integer seconds and meters. */
public final class OrToolsPlanner {
    static { Loader.loadNativeLibraries(); }
    public Optional<List<Integer>> solve(PlanningProblem p){
        if(p.blocked)return Optional.empty();
        RoutingIndexManager manager=new RoutingIndexManager(p.nodes.size(),1,new int[]{0},new int[]{p.end()});
        RoutingModel routing=new RoutingModel(manager);
        try {
            int cost=routing.registerTransitCallback((from,to)->{
                int i=manager.indexToNode(from),j=manager.indexToNode(to);return p.matrix.seconds()[i][j]==null?1_000_000_000L:p.arc(i,j);
            });
            routing.setArcCostEvaluatorOfAllVehicles(cost);
            int transit=routing.registerTransitCallback((from,to)->{
                int i=manager.indexToNode(from),j=manager.indexToNode(to);Long seconds=p.matrix.seconds()[i][j];return seconds==null?1_000_000L:seconds+p.nodes.get(i).service();
            });
            routing.addDimension(transit,86400,86400,false,"Time");RoutingDimension time=routing.getMutableDimension("Time");
            time.cumulVar(routing.start(0)).setRange(p.request.shift().start(),p.request.shift().start());
            time.cumulVar(routing.end(0)).setRange(p.request.shift().start(),p.request.shift().end());
            for(int i=1;i<p.end();i++){
                long index=manager.nodeToIndex(i);time.cumulVar(index).setRange(p.earliest(i),p.latest(i));
                if(!p.nodes.get(i).mandatory())routing.addDisjunction(new long[]{index},p.penalty(i));
            }
            int count=routing.registerUnaryTransitCallback(from->p.nodes.get(manager.indexToNode(from)).task()!=null?1L:0L);
            routing.addDimension(count,0,p.request.maxVisits(),true,"VisitCount");
            // A null arc consumes 1,000,000 seconds, exceeding the 86,400-second hard horizon.
            // This prohibits it even when no feasible path exists; optional self loops remain droppable.
            RoutingSearchParameters params=main.defaultRoutingSearchParameters().toBuilder()
                    .setFirstSolutionStrategy(FirstSolutionStrategy.Value.PARALLEL_CHEAPEST_INSERTION)
                    .setLocalSearchMetaheuristic(LocalSearchMetaheuristic.Value.GUIDED_LOCAL_SEARCH)
                    .setTimeLimit(Duration.newBuilder().setSeconds(p.request.solveSeconds()).build()).build();
            Assignment solution=routing.solveWithParameters(params);
            if(solution==null)return Optional.empty();
            List<Integer> order=new ArrayList<>();long index=routing.start(0);
            while(!routing.isEnd(index)){order.add(manager.indexToNode(index));if(order.size()>p.nodes.size())throw new IllegalStateException("Invalid solver cycle");index=solution.value(routing.nextVar(index));}
            order.add(p.end());return Optional.of(List.copyOf(order));
        }finally{routing.delete();manager.delete();}
    }
}
