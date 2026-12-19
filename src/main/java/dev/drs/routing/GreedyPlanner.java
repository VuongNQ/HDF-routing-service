package dev.drs.routing;

import java.util.*;

/** Feasible cheapest-insertion baseline. Greedy failure is not proof of infeasibility. */
public final class GreedyPlanner {
    public Optional<List<Integer>> solve(PlanningProblem p){
        if(p.blocked)return Optional.empty();
        List<Integer> order=new ArrayList<>(List.of(0,p.end()));
        List<Integer> mandatory=new ArrayList<>();
        for(int i=1;i<p.end();i++)if(p.nodes.get(i).mandatory())mandatory.add(i);
        mandatory.sort(Comparator.comparingInt(p::latest));
        for(int node:mandatory){List<Integer> next=insert(p,order,node);if(next==null)return Optional.empty();order=next;}
        if(p.evaluate(order,true).isEmpty())return Optional.empty();
        while(true){long best=p.evaluate(order,true).orElseThrow().metrics().objectiveCost();List<Integer> bestOrder=null;
            for(int i=1;i<p.rest();i++)if(!order.contains(i)){
                List<Integer> candidate=insert(p,order,i);if(candidate==null)continue;
                var evaluation=p.evaluate(candidate,true);if(evaluation.isPresent()&&evaluation.get().metrics().objectiveCost()<best){best=evaluation.get().metrics().objectiveCost();bestOrder=candidate;}
            }
            if(bestOrder==null)return Optional.of(List.copyOf(order));order=bestOrder;
        }
    }
    private List<Integer> insert(PlanningProblem p,List<Integer> order,int node){
        long best=Long.MAX_VALUE;List<Integer> selected=null;
        for(int k=1;k<order.size();k++){
            List<Integer> c=new ArrayList<>(order);c.add(k,node);var eval=p.evaluate(c,false);
            if(eval.isPresent()&&eval.get().metrics().objectiveCost()<best){best=eval.get().metrics().objectiveCost();selected=c;}
        }
        return selected;
    }
}
