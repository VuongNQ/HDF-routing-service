package dev.drs.routing;

import java.util.*;
import static dev.drs.routing.Model.*;

/** Shared constraint and metrics implementation for both baseline and OR-Tools. */
public final class PlanningProblem {
    public record Node(String kind,Task task,Point point,Window window,int service,boolean mandatory){}
    public record Evaluation(List<Stop> stops,List<Rejected> unscheduled,Metrics metrics){}
    final PlanRequest request;
    final List<Node> nodes=new ArrayList<>();
    final List<Rejected> excluded=new ArrayList<>();
    final Matrix matrix;
    final boolean blocked;
    PlanningProblem(PlanRequest request,RoutingProvider provider){
        this.request=request;nodes.add(new Node("START",null,request.start(),request.shift(),0,true));boolean failed=false;
        for(Task t:request.tasks()){
            String reason=null;
            if(!t.eligible())reason="NOT_ELIGIBLE";
            else if(!t.locationVerified())reason="LOCATION_UNVERIFIED";
            else if(Math.max(t.window().start(),request.shift().start())+t.serviceSeconds()>Math.min(t.window().end(),request.shift().end()))reason="WINDOW_OUTSIDE_SHIFT";
            if(reason!=null){excluded.add(new Rejected(t.id(),reason));failed|=t.mandatory();continue;}
            nodes.add(new Node("TASK",t,t.location(),t.window(),t.serviceSeconds(),t.mandatory()));
        }
        nodes.add(new Node("REST",null,request.rest().location(),request.rest().window(),request.rest().seconds(),true));
        nodes.add(new Node("END",null,request.end(),request.shift(),0,true));
        blocked=failed;matrix=provider.matrix(nodes.stream().map(Node::point).toList(),request.mode());
        require(matrix.seconds().length==nodes.size(),"Matrix does not match planning points");
    }
    int end(){return nodes.size()-1;} int rest(){return nodes.size()-2;}
    int earliest(int i){return Math.max(request.shift().start(),nodes.get(i).window.start());}
    int latest(int i){return Math.min(request.shift().end(),nodes.get(i).window.end())-nodes.get(i).service;}
    long arc(int i,int j){return request.profile().arc(matrix.seconds()[i][j],matrix.meters()[i][j]);}
    long penalty(int i){return request.profile().penalty(nodes.get(i).task);}
    Optional<Evaluation> evaluate(List<Integer> order,boolean requireMandatory){
        if(blocked||order.size()<2||order.getFirst()!=0||order.getLast()!=end()||new HashSet<>(order).size()!=order.size())return Optional.empty();
        Set<Integer> visited=new HashSet<>(order);int visits=0;long travel=0,dist=0,service=0,restTime=0,wait=0,cost=0;int time=request.shift().start();
        List<Stop> stops=new ArrayList<>();List<Rejected> unscheduled=new ArrayList<>(excluded);
        for(int k=0;k<order.size();k++){
            int i=order.get(k);if(i<0||i>=nodes.size())return Optional.empty();Node node=nodes.get(i);
            if(k>0){int p=order.get(k-1);Long s=matrix.seconds()[p][i],m=matrix.meters()[p][i];if(s==null)return Optional.empty();travel+=s;dist+=m;time+=s.intValue();cost+=arc(p,i);}
            int raw=time;time=Math.max(time,earliest(i));wait+=time-raw;if(time>latest(i))return Optional.empty();
            int arrival=time;time+=node.service;
            if(node.task!=null){visits++;service+=node.service;}else if(i==rest())restTime+=node.service;
            stops.add(new Stop(node.kind,node.task==null?null:node.task.id(),node.point,arrival,time));
        }
        if(visits>request.maxVisits())return Optional.empty();
        for(int i=1;i<end();i++)if(!visited.contains(i)){
            Node n=nodes.get(i);if(n.mandatory && requireMandatory)return Optional.empty();
            if(n.task!=null){unscheduled.add(new Rejected(n.task.id(),n.mandatory?"MANDATORY_NOT_PLANNED":"NOT_SELECTED_BY_SOLVER"));if(!n.mandatory)cost+=penalty(i);}
        }
        Metrics metrics=new Metrics(request.tasks().size(),visits,unscheduled.size(),travel,dist,service,restTime,wait,time,cost);
        return Optional.of(new Evaluation(List.copyOf(stops),List.copyOf(unscheduled),metrics));
    }
}
