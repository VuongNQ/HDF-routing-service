package dev.drs.routing;

import java.util.List;
import static dev.drs.routing.Model.*;

public interface RoutingProvider {
    Matrix matrix(List<Point> points, Mode mode);
    Route route(List<Point> points, Mode mode);
}
