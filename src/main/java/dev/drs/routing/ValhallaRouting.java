package dev.drs.routing;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.http.*;
import java.time.Duration;
import java.util.*;
import static dev.drs.routing.Model.*;

/** Direct self-host Valhalla adapter; never falls back silently to another provider. */
public final class ValhallaRouting implements RoutingProvider {
    private final String base, version;
    private final ObjectMapper mapper;
    private final HttpClient http=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    public ValhallaRouting(String base,String version,ObjectMapper mapper){this.base=base.replaceAll("/+$","");this.version=version;this.mapper=mapper;}
    private List<Map<String,Double>> locations(List<Point> points){return points.stream().map(p->Map.of("lat",p.lat(),"lon",p.lon())).toList();}
    private String costing(Mode mode){return mode.name().toLowerCase(Locale.ROOT);}
    private JsonNode post(String path,Map<String,?> payload){
        try {
            HttpRequest req=HttpRequest.newBuilder(URI.create(base+path)).timeout(Duration.ofSeconds(90)).header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(payload))).build();
            HttpResponse<String> response=http.send(req,HttpResponse.BodyHandlers.ofString());
            if(response.statusCode()!=200)throw new UpstreamException("Valhalla returned HTTP "+response.statusCode());
            return mapper.readTree(response.body());
        }catch(InterruptedException e){Thread.currentThread().interrupt();throw new UpstreamException("Valhalla request interrupted");}
        catch(java.io.IOException | tools.jackson.core.JacksonException e){throw new UpstreamException("Valhalla request failed");}
    }
    @Override public Matrix matrix(List<Point> points,Mode mode){
        int n=points.size(); Long[][] seconds=new Long[n][n],meters=new Long[n][n];
        // Bound each request's size; preserve row/column offsets and direction.
        final int block=20;
        for(int rowStart=0;rowStart<n;rowStart+=block)for(int colStart=0;colStart<n;colStart+=block){
            List<Point> sources=points.subList(rowStart,Math.min(rowStart+block,n)),targets=points.subList(colStart,Math.min(colStart+block,n));
            JsonNode json=post("/sources_to_targets",Map.of("sources",locations(sources),"targets",locations(targets),"costing",costing(mode),"units","kilometers","verbose",true));
            JsonNode rows=json.path("sources_to_targets");
            if(!rows.isArray()||rows.size()!=sources.size())throw new UpstreamException("Unexpected Valhalla matrix size");
            for(int i=0;i<sources.size();i++){
                JsonNode row=rows.get(i);if(!row.isArray()||row.size()!=targets.size())throw new UpstreamException("Unexpected matrix row");
                for(int j=0;j<targets.size();j++){
                    JsonNode cell=row.get(j),time=cell.path("time"),distance=cell.path("distance");
                    if(cell.path("from_index").asInt(-1)!=i || cell.path("to_index").asInt(-1)!=j)throw new UpstreamException("Unexpected matrix cell indices");
                    if(time.isNull()&&distance.isNull())continue;
                    if(!time.isNumber()||!distance.isNumber()||time.asDouble()<0||distance.asDouble()<0)throw new UpstreamException("Invalid matrix cell");
                    seconds[rowStart+i][colStart+j]=(long)Math.ceil(time.asDouble());meters[rowStart+i][colStart+j]=Math.round(distance.asDouble()*1000);
                }
            }
        }
        try{return new Matrix(seconds,meters,"valhalla",version);}catch(IllegalArgumentException e){throw new UpstreamException("Invalid upstream matrix");}
    }
    @Override public Route route(List<Point> points,Mode mode){
        List<Leg> result=new ArrayList<>();long totalS=0,totalM=0;
        // Keep waypoint order; chunk long requests with one shared boundary point.
        final int block=16;
        for(int start=0;start<points.size()-1;start+=block-1){
            List<Point> batch=points.subList(start,Math.min(start+block,points.size()));
            JsonNode trip=post("/route",Map.of("locations",locations(batch),"costing",costing(mode),"units","kilometers","shape_format","polyline6")).path("trip");
            JsonNode legs=trip.path("legs");if(!legs.isArray()||legs.size()!=batch.size()-1)throw new UpstreamException("Unexpected route legs");
            for(int index=0;index<legs.size();index++){
                JsonNode leg=legs.get(index),summary=leg.path("summary"),time=summary.path("time"),length=summary.path("length"),shape=leg.path("shape");
                if(!time.isNumber()||!length.isNumber()||!shape.isString())throw new UpstreamException("Invalid route leg");
                long s=(long)Math.ceil(time.asDouble()),m=Math.round(length.asDouble()*1000);if(s<0||m<0)throw new UpstreamException("Invalid route cost");
                result.add(new Leg(s,m,shape.asString(),6));totalS+=s;totalM+=m;
            }
        }
        return new Route(result,totalS,totalM,"valhalla",version);
    }
    public static final class UpstreamException extends RuntimeException {public UpstreamException(String message){super(message);}}
}
