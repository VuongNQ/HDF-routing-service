package dev.drs.routing;

import tools.jackson.databind.ObjectMapper;
import java.util.Map;
import java.util.concurrent.Semaphore;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;
import static dev.drs.routing.Model.*;

@RestController
@RequestMapping("/api/v1")
public class ApiController {
    private final RoutingProvider routing;
    private final PlanningService planning;
    private final Semaphore solving=new Semaphore(2);
    public ApiController(@Value("${drs.routing.provider}") String provider,@Value("${drs.routing.valhalla-url}") String url,@Value("${drs.routing.graph-version}") String version,ObjectMapper mapper){
        routing=switch(provider){case "synthetic"->new SyntheticRouting();case "valhalla"->new ValhallaRouting(url,version,mapper);default->throw new IllegalArgumentException("Unknown routing provider");};
        planning=new PlanningService(routing);
    }
    @PostMapping("/routing/matrix") public Matrix matrix(@RequestBody PointsRequest request){return routing.matrix(request.points(),request.mode());}
    @PostMapping("/routing/route") public Route route(@RequestBody PointsRequest request){return routing.route(request.points(),request.mode());}
    @PostMapping("/schedule/optimize") public PlanResult optimize(@RequestBody PlanRequest request,@RequestParam(defaultValue="true") boolean includeRoute){return run(request,false,includeRoute);}
    @PostMapping("/schedule/baseline") public PlanResult baseline(@RequestBody PlanRequest request,@RequestParam(defaultValue="false") boolean includeRoute){return run(request,true,includeRoute);}
    private PlanResult run(PlanRequest request,boolean baseline,boolean route){
        if(!solving.tryAcquire())throw new ResponseStatusException(HttpStatus.TOO_MANY_REQUESTS,"Planner busy");
        try{return planning.plan(request,baseline,route);}finally{solving.release();}
    }
    @ExceptionHandler(IllegalArgumentException.class) @ResponseStatus(HttpStatus.BAD_REQUEST)
    public Map<String,String> badInput(IllegalArgumentException ex){return Map.of("error","INVALID_REQUEST","message",ex.getMessage());}
    @ExceptionHandler(ValhallaRouting.UpstreamException.class) @ResponseStatus(HttpStatus.BAD_GATEWAY)
    public Map<String,String> badUpstream(ValhallaRouting.UpstreamException ex){return Map.of("error","ROUTING_UNAVAILABLE","message",ex.getMessage());}
}
