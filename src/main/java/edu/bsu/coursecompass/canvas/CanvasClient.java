package edu.bsu.coursecompass.canvas;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import edu.bsu.coursecompass.model.Assignment;
import edu.bsu.coursecompass.model.AssignmentDetails;

import java.io.IOException;
import java.math.BigDecimal;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

/** Read-only access to the current user's Canvas courses and assignments. */
public final class CanvasClient {
    public record ConnectionCheck(String name, long userId, int courseCount) { }
    public record Course(long id, String name, Term termInfo) {
        public record Term(String name, boolean concluded) { }
        public String term() { return termInfo.name(); }
        public boolean concluded() { return termInfo.concluded(); }
    }

    private final URI base;
    private final String token;
    private final HttpClient http;
    private final ObjectMapper mapper = new ObjectMapper();

    public CanvasClient(String canvasUrl, String token) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("A Canvas token is required.");
        }
        if (canvasUrl == null || canvasUrl.isBlank()) {
            throw new IllegalArgumentException("Enter your school's Canvas URL.");
        }
        URI entered;
        try {
            entered = URI.create(canvasUrl.trim());
        } catch (IllegalArgumentException exception) {
            throw new IllegalArgumentException("Enter a valid Canvas URL beginning with https://.");
        }
        URI candidate;
        try {
            candidate = new URI(entered.getScheme(), null, entered.getHost(),
                    entered.getPort(), "/", null, null);
        } catch (URISyntaxException exception) {
            throw new IllegalArgumentException("Enter a valid Canvas URL beginning with https://.");
        }
        boolean localTest = "http".equalsIgnoreCase(candidate.getScheme())
                && ("localhost".equalsIgnoreCase(candidate.getHost())
                || "127.0.0.1".equals(candidate.getHost()));
        if (!("https".equalsIgnoreCase(candidate.getScheme()) || localTest)
                || candidate.getHost() == null) {
            throw new IllegalArgumentException("Canvas URL must use HTTPS.");
        }
        this.base = candidate;
        this.token = token.trim();
        this.http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    }

    public ConnectionCheck checkConnection() throws IOException, InterruptedException {
        JsonNode profile = mapper.readTree(send(base.resolve("api/v1/users/self")).body());
        long userId = profile.path("id").asLong(-1);
        if (userId < 0) {
            throw new IOException("Canvas did not return a valid user profile.");
        }
        String name = profile.path("name").asText("Canvas user");
        int courseCount = fetchCourses().size();
        return new ConnectionCheck(name, userId, courseCount);
    }

    public List<Assignment> fetchAssignments() throws IOException, InterruptedException {
        return fetchAssignments(fetchCourses());
    }

    public List<Course> fetchCourses() throws IOException, InterruptedException {
        List<Course> courses = new ArrayList<>();
        for (JsonNode course : getPages("api/v1/courses?enrollment_type=student&per_page=100&include%5B%5D=term&include%5B%5D=concluded")) {
            long id = course.path("id").asLong(-1);
            if (id >= 0) {
                courses.add(new Course(id, course.path("name").asText("Course " + id),
                        new Course.Term(course.path("term").path("name").asText("Term not provided"),
                        course.path("concluded").asBoolean(false)
                                || "completed".equals(course.path("workflow_state").asText()))));
            }
        }
        return List.copyOf(courses);
    }

    public List<Assignment> fetchAssignments(List<Course> selectedCourses) throws IOException, InterruptedException {
        List<Assignment> result = new ArrayList<>();
        for (Course course : selectedCourses) {
            long courseId = course.id();
            String courseName = course.name();
            for (JsonNode item : getPages("api/v1/courses/" + courseId
                    + "/assignments?per_page=100")) {
                long assignmentId = item.path("id").asLong(-1);
                if (assignmentId < 0) {
                    continue;
                }
                String title = item.path("name").asText("Untitled assignment");
                JsonNode dueNode = item.path("due_at");
                LocalDate dueDate = dueNode.isNull() || dueNode.isMissingNode()
                        ? null
                        : OffsetDateTime.parse(dueNode.asText())
                                .atZoneSameInstant(ZoneId.systemDefault()).toLocalDate();
                JsonNode pointsNode = item.path("points_possible");
                BigDecimal points = pointsNode.isNumber() ? pointsNode.decimalValue() : BigDecimal.ZERO;
                AssignmentDetails details = AssignmentDetails.builder().course(courseName).title(title)
                        .dueDate(dueDate).points(points).build();
                result.add(new Assignment("canvas:" + courseId + ":" + assignmentId,
                        details, Assignment.Source.CANVAS));
            }
        }
        return result;
    }

    private List<JsonNode> getPages(String relativePath) throws IOException, InterruptedException {
        List<JsonNode> items = new ArrayList<>();
        URI next = base.resolve(relativePath);
        for (int page = 0; next != null && page < 100; page++) {
            HttpResponse<String> response = send(next);
            JsonNode body = mapper.readTree(response.body());
            if (!body.isArray()) {
                throw new IOException("Canvas returned an unexpected response.");
            }
            body.forEach(items::add);
            next = nextPage(response.headers().firstValue("Link").orElse(""));
        }
        if (next != null) {
            throw new IOException("Canvas returned too many pages to sync safely.");
        }
        return items;
    }

    private HttpResponse<String> send(URI uri) throws IOException, InterruptedException {
        requireSameHost(uri);
        HttpRequest request = HttpRequest.newBuilder(uri)
                .timeout(Duration.ofSeconds(20))
                .header("Authorization", "Bearer " + token)
                .header("Accept", "application/json")
                .GET().build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 401) {
            throw new IOException("Canvas rejected this token (HTTP 401). Check the URL, token, and expiration date.");
        }
        if (response.statusCode() == 403) {
            throw new IOException("Canvas denied access (HTTP 403). This account may lack permission for the requested data.");
        }
        if (response.statusCode() == 404) {
            throw new IOException("Canvas API endpoint was not found (HTTP 404). Check the Canvas URL.");
        }
        if (response.statusCode() != 200) {
            throw new IOException("Canvas request failed (HTTP " + response.statusCode() + ").");
        }
        return response;
    }

    private URI nextPage(String linkHeader) throws IOException {
        for (String part : linkHeader.split(",")) {
            if (part.contains("rel=\"next\"") || part.contains("rel=next")) {
                int start = part.indexOf('<');
                int end = part.indexOf('>', start + 1);
                if (start < 0 || end < 0) {
                    throw new IOException("Canvas returned an invalid pagination link.");
                }
                return URI.create(part.substring(start + 1, end));
            }
        }
        return null;
    }

    private void requireSameHost(URI uri) throws IOException {
        if (!base.getHost().equalsIgnoreCase(uri.getHost())
                || !base.getScheme().equalsIgnoreCase(uri.getScheme())
                || base.getPort() != uri.getPort()) {
            throw new IOException("Canvas pagination pointed to a different server.");
        }
    }
}
