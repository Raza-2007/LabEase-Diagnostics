package lab;

import com.sun.net.httpserver.HttpServer;
import lab.service.BookingService;
import lab.store.BookingStore;
import lab.web.Router;

import java.net.InetSocketAddress;
import java.nio.file.Path;
import java.util.concurrent.Executors;

/**
 * Entry point. Builds the objects from the bottom layer up (store -> service -> router),
 * then starts the web server and waits for browser requests.
 */
public class Main {
    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;

        BookingStore store = new BookingStore(Path.of("data", "bookings.txt"));
        BookingService service = new BookingService(store);
        service.seedIfEmpty();

        HttpServer server = HttpServer.create(new InetSocketAddress("localhost", port), 0);
        server.createContext("/", new Router(service, Path.of("public")));
        server.setExecutor(Executors.newFixedThreadPool(4));   // handle up to 4 requests at once
        server.start();

        System.out.println("LabEase Diagnostics is running.");
        System.out.println("Open http://localhost:" + port + " in your browser. Press Ctrl+C to stop.");
    }
}
