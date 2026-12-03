import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.time.format.DateTimeParseException;
import java.util.*;

public class WebServer {
    interface Action { String run(Map<String, String> p) throws Exception; }

    static final TripFeed feed = new TripFeed();

    public static void main(String[] args) throws IOException {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        seed();
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        server.createContext("/", ex -> send(ex, 200, "text/html; charset=utf-8", Page.HTML));
        server.createContext("/api/feed", ex -> {
            try {
                send(ex, 200, "application/json; charset=utf-8", feedJson(parse(ex).get("origin")));
            } catch (Exception e) {
                send(ex, 200, "application/json; charset=utf-8", "[]");
            }
        });

        post(server, "/api/publish-ride", p -> {
            RideShareTrip r = new RideShareTrip(str(p, "origin"), str(p, "destination"),
                LocalDateTime.parse(str(p, "departure")), str(p, "driver"), str(p, "vehicle"),
                Integer.parseInt(str(p, "seats")), Double.parseDouble(str(p, "price")));
            feed.publish(r);
            return "Published ride #" + r.getId() + " from " + r.getOrigin() + " to " + r.getDestination();
        });

        post(server, "/api/publish-parcel", p -> {
            ParcelDeliveryTrip t = new ParcelDeliveryTrip(str(p, "origin"), str(p, "destination"),
                LocalDateTime.parse(str(p, "departure")), str(p, "courier"),
                Double.parseDouble(str(p, "capacity")), Double.parseDouble(str(p, "price")));
            feed.publish(t);
            return "Published parcel trip #" + t.getId() + " from " + t.getOrigin() + " to " + t.getDestination();
        });

        post(server, "/api/book", p -> {
            TripListing t = find(Integer.parseInt(str(p, "id")));
            double qty = Double.parseDouble(str(p, "qty"));
            double cost = t.quote(qty);
            t.book(qty);
            String unit = t.getCategory().equals("Parcel") ? "kg" : "seat(s)";
            return String.format(Locale.US, "Booked %.1f %s on #%d (%s). Cost Rs.%.2f",
                qty, unit, t.getId(), t.getCategory(), cost);
        });

        server.start();
        System.out.println("Trip Feed running at http://localhost:" + port);
    }

    static void seed() {
        feed.publish(new RideShareTrip("Chennai", "Bengaluru", LocalDateTime.of(2026, 12, 5, 7, 30), "Arjun", "Swift Dzire", 4, 650));
        feed.publish(new RideShareTrip("Chennai", "Puducherry", LocalDateTime.of(2026, 12, 3, 18, 0), "Meera", "Innova", 3, 180));
        feed.publish(new ParcelDeliveryTrip("Chennai", "Bengaluru", LocalDateTime.of(2026, 12, 5, 9, 0), "Ravi", 20, 25));
        feed.publish(new ParcelDeliveryTrip("Madurai", "Chennai", LocalDateTime.of(2026, 12, 4, 14, 0), "Kumar", 50, 18));
    }

    static TripListing find(int id) {
        for (TripListing t : feed.unifiedFeed()) if (t.getId() == id) return t;
        throw new IllegalArgumentException("No listing with id #" + id);
    }

    static String feedJson(String origin) {
        List<TripListing> items = (origin == null || origin.isBlank())
            ? feed.unifiedFeed() : feed.searchFrom(origin);
        StringJoiner sj = new StringJoiner(",", "[", "]");
        for (TripListing t : items) {
            String unit = t.getCategory().equals("Parcel") ? "kg" : "seats";
            sj.add(String.format(Locale.US,
                "{\"id\":%d,\"category\":\"%s\",\"origin\":\"%s\",\"destination\":\"%s\",\"departure\":\"%s\",\"provider\":\"%s\",\"details\":\"%s\",\"unit\":\"%s\",\"open\":%b}",
                t.getId(), t.getCategory(), Json.esc(t.getOrigin()), Json.esc(t.getDestination()),
                t.getDeparture().format(TripListing.FMT), Json.esc(t.provider), Json.esc(t.describe()),
                unit, t.hasCapacity()));
        }
        return sj.toString();
    }

    static String str(Map<String, String> p, String k) {
        return p.getOrDefault(k, "").trim();
    }

    static void post(HttpServer s, String path, Action action) {
        s.createContext(path, ex -> {
            String json;
            try {
                String msg = action.run(parse(ex));
                json = "{\"ok\":true,\"message\":\"" + Json.esc(msg) + "\"}";
            } catch (DateTimeParseException e) {
                json = "{\"ok\":false,\"message\":\"Departure must be a date and time\"}";
            } catch (NumberFormatException e) {
                json = "{\"ok\":false,\"message\":\"Please enter valid numbers\"}";
            } catch (Exception e) {
                json = "{\"ok\":false,\"message\":\"" + Json.esc(e.getMessage()) + "\"}";
            }
            send(ex, 200, "application/json; charset=utf-8", json);
        });
    }

    static Map<String, String> parse(HttpExchange ex) throws IOException {
        String raw = ex.getRequestURI().getRawQuery();
        String body = new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        String all = (raw == null ? "" : raw) + "&" + body;
        Map<String, String> map = new HashMap<>();
        for (String pair : all.split("&")) {
            if (pair.isEmpty()) continue;
            String[] kv = pair.split("=", 2);
            map.put(URLDecoder.decode(kv[0], StandardCharsets.UTF_8),
                    kv.length > 1 ? URLDecoder.decode(kv[1], StandardCharsets.UTF_8) : "");
        }
        return map;
    }

    static void send(HttpExchange ex, int code, String type, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        ex.getResponseHeaders().set("Content-Type", type);
        ex.sendResponseHeaders(code, bytes.length);
        ex.getResponseBody().write(bytes);
        ex.close();
    }
}
