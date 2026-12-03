package edu.bsu.coursecompass.canvas;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import edu.bsu.coursecompass.model.Assignment;
import org.junit.jupiter.api.*;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import static org.junit.jupiter.api.Assertions.*;

class CanvasClientTest {
    private HttpServer server;
    private String base;
    private final List<String> methods=new CopyOnWriteArrayList<>();
    private final List<String> paths=new CopyOnWriteArrayList<>();
    private final List<String> authorization=new CopyOnWriteArrayList<>();
    @BeforeEach void setup() throws Exception {
        server=HttpServer.create(new InetSocketAddress("127.0.0.1",0),0);
        base="http://127.0.0.1:"+server.getAddress().getPort();
        server.createContext("/", this::handle); server.start();
    }
    @AfterEach void stop() { server.stop(0); }
    private CanvasClient client() { return new CanvasClient(base+"/courses/3", "test-token"); }
    @Test void returnsAccountName() throws Exception { assertEquals("Student", client().checkConnection().name()); }
    @Test void returnsAccountId() throws Exception { assertEquals(42, client().checkConnection().userId()); }
    @Test void returnsCourseCount() throws Exception { assertEquals(1, client().checkConnection().courseCount()); }
    @Test void followsAssignmentPagination() throws Exception { assertEquals(2, client().fetchAssignments().size()); }
    @Test void preservesCanvasId() throws Exception { assertEquals("canvas:3:7", client().fetchAssignments().getFirst().id()); }
    @Test void preservesDecimalPoints() throws Exception { assertEquals("12.5", client().fetchAssignments().getFirst().displayPoints()); }
    @Test void allowsMissingDeadline() throws Exception { assertNull(client().fetchAssignments().getLast().dueDate()); }
    @Test void importedSourceIsCanvas() throws Exception { assertEquals(Assignment.Source.CANVAS, client().fetchAssignments().getFirst().source()); }
    @Test void onlyUsesReadOnlyRequests() throws Exception {
        client().fetchAssignments(); assertTrue(methods.stream().allMatch("GET"::equals));
    }
    @Test void sendsTokenToConfiguredServer() throws Exception {
        client().fetchAssignments(); assertTrue(authorization.stream().allMatch("Bearer test-token"::equals));
    }
    @Test void requestsOnlySelectedCourseAssignments() throws Exception {
        client().fetchAssignments(List.of(new CanvasClient.Course(3,"CS",new CanvasClient.Course.Term("Fall",false))));
        assertTrue(paths.stream().allMatch(path -> path.equals("/api/v1/courses/3/assignments")));
    }
    @Test void emptySelectionMakesNoRequests() throws Exception {
        client().fetchAssignments(List.of()); assertTrue(paths.isEmpty());
    }
    @ParameterizedTest @ValueSource(strings={"401","403","404","500"})
    void reportsHttpFailure(String status) {
        server.removeContext("/"); server.createContext("/", exchange -> {
            exchange.sendResponseHeaders(Integer.parseInt(status),-1); exchange.close();
        });
        assertThrows(IOException.class, () -> client().checkConnection());
    }
    @Test void rejectsPaginationToAnotherHost() {
        server.removeContext("/"); server.createContext("/", exchange -> {
            exchange.getResponseHeaders().set("Link","<https://example.invalid/leak>; rel=\"next\""); respond(exchange,"[]");
        });
        assertThrows(IOException.class, () -> client().fetchCourses());
    }
    @Test void preservesAccountDetailsWithNoCourses() throws Exception {
        server.createContext("/api/v1/courses", exchange -> respond(exchange,"[]"));
        assertEquals(new CanvasClient.ConnectionCheck("Student",42,0), client().checkConnection());
    }
    @Test void rejectsInsecureRemoteUrl() {
        assertThrows(IllegalArgumentException.class, () -> new CanvasClient("http://example.com", "test-token"));
    }
    @Test void rejectsBlankToken() {
        assertThrows(IllegalArgumentException.class, () -> new CanvasClient("https://example.com", " "));
    }
    private void handle(HttpExchange exchange) throws IOException {
        methods.add(exchange.getRequestMethod()); paths.add(exchange.getRequestURI().getPath());
        authorization.add(exchange.getRequestHeaders().getFirst("Authorization"));
        String path=exchange.getRequestURI().getPath();
        if(path.endsWith("users/self")) { respond(exchange,"{\"id\":42,\"name\":\"Student\"}"); return; }
        if(path.endsWith("/courses")) { respond(exchange,"[{\"id\":3,\"name\":\"CS222\"}]"); return; }
        if(exchange.getRequestURI().getRawQuery().contains("page=2")) {
            respond(exchange,"[{\"id\":8,\"name\":\"Undated\",\"due_at\":null,\"points_possible\":0}]"); return;
        }
        exchange.getResponseHeaders().set("Link","<"+base+"/api/v1/courses/3/assignments?page=2>; rel=\"next\"");
        respond(exchange,"[{\"id\":7,\"name\":\"Essay\",\"due_at\":\"2026-12-03T18:00:00Z\",\"points_possible\":12.5}]");
    }
    private void respond(HttpExchange exchange, String body) throws IOException {
        byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type","application/json"); exchange.sendResponseHeaders(200,bytes.length);
        try(var output=exchange.getResponseBody()) { output.write(bytes); }
    }
}
