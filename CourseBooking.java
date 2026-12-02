import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.Executors;

public final class CourseBooking {
    public static void main(String[] args) throws Exception {
        if (args.length == 1 && args[0].equals("--jdbc-check")) {
            try (var connection = connect(); var statement = connection.createStatement();
                 var rows = statement.executeQuery("SELECT current_database(), version()")) {
                rows.next();
                System.out.println("JDBC driver: " + connection.getMetaData().getDriverVersion());
                System.out.println("Database: " + rows.getString(1));
                System.out.println("Server: " + rows.getString(2));
                try (var results = statement.executeQuery(
                        "SELECT id, title FROM booking.course ORDER BY id")) {
                    while (results.next()) {
                        System.out.printf("Course row: %d | %s%n", results.getInt(1), results.getString(2));
                    }
                }
            }
            return;
        }
        var server = HttpServer.create(new InetSocketAddress(
            System.getenv().getOrDefault("APP_HOST", "127.0.0.1"),
            Integer.parseInt(System.getenv().getOrDefault("APP_PORT", "8080"))), 0);
        server.createContext("/", CourseBooking::handle);
        server.setExecutor(Executors.newFixedThreadPool(4));
        server.start();
        System.out.println("Course Booking listening on " + server.getAddress());
    }

    private static Connection connect() throws SQLException {
        return DriverManager.getConnection(System.getenv("DB_URL"), "course_app", System.getenv("DB_PASSWORD"));
    }

    private static void handle(HttpExchange request) throws IOException {
        try {
            String path = request.getRequestURI().getPath();
            String method = request.getRequestMethod();
            if (method.equals("GET") && path.equals("/health")) {
                try (var connection = connect(); var query = connection.createStatement();
                     var rows = query.executeQuery("SELECT 1")) {
                    rows.next();
                    send(request, 200, "text/plain", "openGauss query: " + rows.getInt(1) + "\n");
                }
            } else if (method.equals("GET") && path.equals("/")) {
                send(request, 200, "text/html", page(""));
            } else if (method.equals("POST") && path.equals("/reserve")) {
                reserve(request);
            } else {
                send(request, 404, "text/plain", "页面不存在");
            }
        } catch (SQLException failure) {
            System.err.println("Database request failed: " + failure.getSQLState());
            send(request, 503, "text/plain", "数据库暂时无法响应");
        } finally {
            request.close();
        }
    }

    private static void reserve(HttpExchange request) throws IOException, SQLException {
        byte[] body = request.getRequestBody().readNBytes(2049);
        if (body.length > 2048) {
            send(request, 413, "text/plain", "表单过大");
            return;
        }
        Map<String, String> data = new HashMap<>();
        try {
            for (String field : new String(body, StandardCharsets.UTF_8).split("&")) {
                String[] pair = field.split("=", 2);
                if (pair.length == 2) {
                    data.put(pair[0], URLDecoder.decode(pair[1], StandardCharsets.UTF_8));
                }
            }
            int course = Integer.parseInt(data.getOrDefault("course", ""));
            String student = data.getOrDefault("student", "").trim();
            if (course < 1 || !student.matches("[A-Za-z0-9]{3,20}")) {
                throw new IllegalArgumentException();
            }
            try (var connection = connect(); var insert = connection.prepareStatement(
                    "INSERT INTO booking.reservation(course_id, student_no) VALUES (?, ?)")) {
                insert.setInt(1, course);
                insert.setString(2, student);
                insert.executeUpdate();
            }
            send(request, 201, "text/html", page("预约成功"));
        } catch (IllegalArgumentException failure) {
            send(request, 400, "text/html", page("请输入有效课程和 3–20 位字母或数字组成的学号"));
        } catch (SQLException failure) {
            switch (failure.getSQLState()) {
                case "23505" -> send(request, 409, "text/html", page("该学号已预约此课程"));
                case "23503" -> send(request, 400, "text/html", page("所选课程不存在"));
                default -> throw failure;
            }
        }
    }

    private static String page(String message) throws SQLException {
        StringBuilder options = new StringBuilder();
        try (var connection = connect(); var query = connection.createStatement();
             var rows = query.executeQuery("SELECT id, title FROM booking.course ORDER BY id")) {
            while (rows.next()) {
                options.append("<option value=\"").append(rows.getInt(1)).append("\">")
                    .append(escape(rows.getString(2))).append("</option>");
            }
        }
        StringBuilder reservations = new StringBuilder();
        try (var connection = connect(); var query = connection.createStatement();
             var rows = query.executeQuery("""
                 SELECT c.title, COUNT(r.course_id) AS total
                 FROM booking.course c LEFT JOIN booking.reservation r ON c.id = r.course_id
                 GROUP BY c.id, c.title ORDER BY c.id
                 """)) {
            while (rows.next()) {
                reservations.append("<tr><td>").append(escape(rows.getString(1)))
                    .append("</td><td>").append(rows.getLong(2)).append("</td></tr>");
            }
        }
        return """
            <!doctype html><html lang="zh-CN"><meta charset="utf-8">
            <meta name="viewport" content="width=device-width,initial-scale=1">
            <title>课程预约</title><style>
            *{box-sizing:border-box}body{background:#f2f5f3;color:#102d24;font:17px system-ui;margin:0}
            main{max-width:780px;margin:50px auto;padding:28px}
            h1{font-size:46px;margin:0 0 27px}.panel{background:white;border:1px solid #d5dfd8;
            border-radius:14px;margin:0 0 20px;padding:24px}h2{margin:0 0 15px;font-size:21px}
            form{display:flex;gap:12px;flex-wrap:wrap;align-items:end}
            label{display:grid;gap:6px;flex:1;min-width:180px}
            button,input,select{font:inherit;padding:9px 11px;border:1px solid #aabdb2;border-radius:6px}
            button{background:#176147;color:white;border-color:#176147}
            table{width:100%%;border-collapse:collapse;text-align:left}
            td,th{border-bottom:1px solid #d5dfd8;padding:9px 0}
            .message{color:#124a38;font-weight:650}
            </style><main><h1>课程预约</h1>
            <section class="panel"><h2>提交预约</h2><form action="/reserve" method="post">
            <label>课程<select name="course">%s</select></label>
            <label>学号<input name="student" maxlength="20" required></label>
            <button type="submit">预约</button></form><p class="message" role="status">%s</p></section>
            <section class="panel"><h2>预约统计</h2><table><thead><tr><th>课程</th><th>预约人数</th>
            </tr></thead><tbody>%s</tbody></table></section></main></html>
            """.formatted(options, escape(message), reservations);
    }

    private static String escape(String value) {
        return value.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
            .replace("\"", "&quot;").replace("'", "&#39;");
    }

    private static void send(HttpExchange request, int status, String type, String text) throws IOException {
        byte[] body = text.getBytes(StandardCharsets.UTF_8);
        request.getResponseHeaders().set("Content-Type", type + "; charset=utf-8");
        request.getResponseHeaders().set("Cache-Control", "no-store");
        request.sendResponseHeaders(status, body.length);
        request.getResponseBody().write(body);
    }
}
