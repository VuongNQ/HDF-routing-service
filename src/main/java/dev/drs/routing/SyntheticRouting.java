package dev.drs.routing;

import java.util.*;
import static dev.drs.routing.Model.*;

/** Deterministic synthetic cost model. Not actual road distances, traffic, or route geometry. */
public final class SyntheticRouting implements RoutingProvider {
    @Override public Matrix matrix(List<Point> points,Mode mode){
        int n=points.size(); Long[][] seconds=new Long[n][n],meters=new Long[n][n];
        for(int i=0;i<n;i++)for(int j=0;j<n;j++){
            if(i==j || points.get(i).equals(points.get(j))){seconds[i][j]=0L;meters[i][j]=0L;continue;}
            Point a=points.get(i),b=points.get(j);
            double lat=Math.toRadians(b.lat()-a.lat()),lon=Math.toRadians(b.lon()-a.lon());
            double h=Math.pow(Math.sin(lat/2),2)+Math.cos(Math.toRadians(a.lat()))*Math.cos(Math.toRadians(b.lat()))*Math.pow(Math.sin(lon/2),2);
            long m=Math.round(6371000*2*Math.asin(Math.sqrt(Math.min(1,h)))*1.25);
            meters[i][j]=m; seconds[i][j]=Math.round(m/(mode==Mode.AUTO?8.0:7.0))+60+Math.floorMod(a.hashCode()*17+b.hashCode()*29,90);
        }
        return new Matrix(seconds,meters,"synthetic","synthetic-v1");
    }
    @Override public Route route(List<Point> points,Mode mode){
        Matrix matrix=matrix(points,mode); List<Leg> legs=new ArrayList<>();long seconds=0,meters=0;
        for(int i=0;i<points.size()-1;i++){long s=matrix.seconds()[i][i+1],m=matrix.meters()[i][i+1];seconds+=s;meters+=m;legs.add(new Leg(s,m,null,6));}
        return new Route(legs,seconds,meters,"synthetic","synthetic-v1");
    }
}
