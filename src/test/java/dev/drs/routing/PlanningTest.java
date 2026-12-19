package dev.drs.routing;

import org.junit.jupiter.api.Test;
import java.time.LocalDate;
import java.util.*;
import static org.junit.jupiter.api.Assertions.*;
import static dev.drs.routing.Model.*;

class PlanningTest {
    static final Point DEPOT=new Point(10,106),A=new Point(10.01,106),B=new Point(10.02,106);
    static final Window SHIFT=new Window(8*3600,17*3600),WIDE=SHIFT;
    Task task(String id,Point point,boolean eligible,boolean verified,boolean mandatory,Window w){return new Task(id,point,eligible,verified,mandatory,50,1200,w);}
    PlanRequest request(List<Task> tasks,int max){return new PlanRequest(LocalDate.of(2026,12,19),DEPOT,DEPOT,SHIFT,new Rest(DEPOT,new Window(12*3600,13*3600),3600),Mode.MOTORCYCLE,Profile.BALANCED,max,1,tasks);}
    @Test void baselineAndSolverRespectConstraints(){
        var request=request(List.of(task("A",A,true,true,true,new Window(9*3600,10*3600)),task("B",B,true,true,false,WIDE),task("paid",B,false,true,false,WIDE),task("unknown",B,true,false,false,WIDE)),1);
        var service=new PlanningService(new SyntheticRouting());
        for(boolean baseline:List.of(true,false)){
            var result=service.plan(request,baseline,false);
            assertEquals("FEASIBLE",result.status());assertEquals(1,result.metrics().scheduled());assertEquals(3,result.metrics().rejected());
            assertTrue(result.stops().stream().anyMatch(s->s.kind().equals("REST")&&s.arrival()==12*3600&&s.departure()==13*3600));
            assertTrue(result.stops().stream().anyMatch(s->"A".equals(s.taskId())&&s.arrival()>=9*3600&&s.departure()<=10*3600));
            assertTrue(result.unscheduled().stream().anyMatch(r->r.reason().equals("NOT_ELIGIBLE")));
            assertTrue(result.unscheduled().stream().anyMatch(r->r.reason().equals("LOCATION_UNVERIFIED")));
            assertTrue(result.metrics().endAt()<=SHIFT.end());
        }
    }
    @Test void incompatibleMandatoryAppointmentsCannotBeDropped(){
        Window shortWindow=new Window(9*3600,9*3600+1200);
        var result=new PlanningService(new SyntheticRouting()).plan(request(List.of(task("A",A,true,true,true,shortWindow),task("B",B,true,true,true,shortWindow)),10),false,false);
        assertEquals("NO_SOLUTION_FOUND",result.status());assertNull(result.metrics());
    }
    @Test void mandatoryButIneligibleIsBlocked(){
        var result=new PlanningService(new SyntheticRouting()).plan(request(List.of(task("A",A,false,true,true,WIDE)),10),false,false);
        assertEquals("BLOCKED_BY_VALIDATION",result.status());
    }
    @Test void unreachableOptionalArcIsNotZero(){
        RoutingProvider provider=new RoutingProvider(){
            public Matrix matrix(List<Point> points,Mode mode){var m=new SyntheticRouting().matrix(points,mode);for(int j=0;j<points.size();j++)if(j!=1){m.seconds()[1][j]=null;m.meters()[1][j]=null;m.seconds()[j][1]=null;m.meters()[j][1]=null;}return m;}
            public Route route(List<Point> points,Mode mode){throw new AssertionError("No route requested");}
        };
        var result=new PlanningService(provider).plan(request(List.of(task("A",A,true,true,false,WIDE)),10),false,false);
        assertEquals("FEASIBLE",result.status());assertEquals(0,result.metrics().scheduled());
    }
    @Test void syntheticCostDoesNotDependOnListOrder(){
        var s=new SyntheticRouting();var x=s.matrix(List.of(A,B),Mode.MOTORCYCLE);var y=s.matrix(List.of(DEPOT,A,B),Mode.MOTORCYCLE);
        assertEquals(x.seconds()[0][1],y.seconds()[1][2]);assertEquals(x.meters()[0][1],y.meters()[1][2]);
    }
    @Test void matrixRejectsPartialNullAndInvalidCoordinate(){
        assertThrows(IllegalArgumentException.class,()->new Matrix(new Long[][]{{0L,null},{1L,0L}},new Long[][]{{0L,1L},{1L,0L}},"test","v1"));
        assertThrows(IllegalArgumentException.class,()->new Point(91,106));
    }
    @Test void serviceTimeIsIncludedAndRouteRecheckIsFlagged(){
        var service=new PlanningService(new SyntheticRouting());
        var result=service.plan(request(List.of(task("A",A,true,true,true,WIDE)),4),false,true);
        assertEquals("FEASIBLE",result.status());assertEquals(1200,result.metrics().serviceSeconds());assertNotNull(result.route());assertFalse(result.routeNeedsReview());
        assertEquals(result.metrics().travelSeconds(),result.route().seconds());
    }
}
