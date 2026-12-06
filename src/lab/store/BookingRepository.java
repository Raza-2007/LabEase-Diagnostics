package lab.store;

import lab.model.Booking;

import java.util.List;

/**
 * Storage contract for bookings. Implemented by the local file store ({@link BookingStore})
 * and the Supabase REST store ({@link SupabaseBookingStore}).
 */
public interface BookingRepository {
    List<Booking> loadAll();

    void insert(Booking booking);

    void update(Booking booking);
}
