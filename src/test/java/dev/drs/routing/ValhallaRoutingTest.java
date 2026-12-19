package dev.drs.routing;

import com.sun.net.httpserver.HttpServer;
import tools.jackson.databind.json.JsonMapper;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static dev.drs.routing.Model.*;

class ValhallaRoutingTest {
    @Test void convertsUnitsAndPreservesNullAndDirectedCosts() throws Exception {
        HttpServer server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        String json="""
            {"sources_to_targets":[[{"from_index":0,"to_index":0,"time":0,"distance":0},{"from_index":0,"to_index":1,"time":23.1,"distance":1.5}],[{"from_index":1,"to_index":0,"time":null,"distance":null},{"from_index":1,"to_index":1,"time":0,"distance":0}]]}
            """;
        server.createContext("/sources_to_targets", exchange->{byte[] bytes=json.getBytes(StandardCharsets.UTF_8);exchange.sendResponseHeaders(200,bytes.length);try(var out=exchange.getResponseBody()){out.write(bytes);}});
        server.start();try {
            var adapter=new ValhallaRouting("http://127.0.0.1:"+server.getAddress().getPort(),"test-graph",JsonMapper.builder().build());
            var m=adapter.matrix(List.of(new Point(10,106),new Point(10.01,106)),Mode.AUTO);
            assertEquals(24L,m.seconds()[0][1]);assertEquals(1500L,m.meters()[0][1]);assertNull(m.seconds()[1][0]);assertEquals("test-graph",m.graphVersion());
        }finally{server.stop(0);}
    }
}
