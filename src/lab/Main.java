package lab;

import com.sun.net.httpserver.HttpServer;
import lab.service.BookingService;
import lab.store.BookingRepository;
import lab.store.BookingStore;
import lab.store.Env;
import lab.store.SupabaseBookingStore;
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
        Env env = Env.load(Path.of(".env"));
        int port = args.length > 0 ? Integer.parseInt(args[0]) : Integer.parseInt(env.get("PORT", "8080"));
        String host = env.get("HOST", "0.0.0.0");
        String staffPin = env.get("STAFF_PIN", "1234");

        BookingRepository store = createStore(env);
        BookingService service = new BookingService(store);
        service.seedIfEmpty();

        HttpServer server = HttpServer.create(new InetSocketAddress(host, port), 0);
        server.createContext("/", new Router(service, Path.of("public"), staffPin));
        server.setExecutor(Executors.newFixedThreadPool(4));   // handle up to 4 requests at once
        server.start();

        System.out.println("LabEase Diagnostics is running.");
        System.out.println("Open http://localhost:" + port + " in your browser. Press Ctrl+C to stop.");
    }

    private static BookingRepository createStore(Env env) {
        String supabaseUrl = env.get("SUPABASE_URL");
        String supabaseKey = env.firstNonEmpty("SUPABASE_SERVICE_ROLE_KEY", "SUPABASE_KEY", "SUPABASE_ANON_KEY");
        if (!supabaseUrl.isEmpty() && !supabaseKey.isEmpty()) {
            System.out.println("Storage: Supabase (" + supabaseUrl + ")");
            return new SupabaseBookingStore(supabaseUrl, supabaseKey);
        }
        System.out.println("Storage: local file (data/bookings.txt). Set SUPABASE_URL and SUPABASE_SERVICE_ROLE_KEY to use Supabase.");
        return new BookingStore(Path.of("data", "bookings.txt"));
    }
}
