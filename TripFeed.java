import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.stream.Collectors;

// ---------- Base class ----------
abstract class TripListing implements Comparable<TripListing> {
    private static int nextId = 1;
    protected static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd MMM yyyy, HH:mm");

    protected final int id;
    protected final String origin;
    protected final String destination;
    protected final LocalDateTime departure;
    protected final String provider;

    protected TripListing(String origin, String destination, LocalDateTime departure, String provider) {
        if (origin == null || origin.isBlank() || destination == null || destination.isBlank())
            throw new IllegalArgumentException("Origin and destination are required");
        if (departure == null)
            throw new IllegalArgumentException("Departure time is required");
        this.id = nextId++;
        this.origin = origin.trim();
        this.destination = destination.trim();
        this.departure = departure;
        this.provider = provider.trim();
    }

    // Each listing type defines its own pricing, booking and capacity rules
    public abstract double quote(double quantity);
    public abstract void book(double quantity);
    public abstract boolean hasCapacity();
    public abstract String getCategory();
    public abstract String describe();

    public int getId()              { return id; }
    public String getOrigin()       { return origin; }
    public String getDestination()  { return destination; }
    public LocalDateTime getDeparture() { return departure; }

    public String summary() {
        return String.format(Locale.US, "#%d  %-13s %s -> %s  |  %s  |  by %s",
            id, getCategory(), origin, destination, departure.format(FMT), provider);
    }

    @Override
    public int compareTo(TripListing other) {
        return departure.compareTo(other.departure);
    }
}

// ---------- Ride share: sells seats ----------
class RideShareTrip extends TripListing {
    private final int seatsTotal;
    private int seatsBooked = 0;
    private final double pricePerSeat;
    private final String vehicle;

    public RideShareTrip(String origin, String destination, LocalDateTime departure,
                         String driver, String vehicle, int seats, double pricePerSeat) {
        super(origin, destination, departure, driver);
        if (seats < 1) throw new IllegalArgumentException("A ride needs at least 1 seat");
        if (pricePerSeat <= 0) throw new IllegalArgumentException("Price must be positive");
        this.seatsTotal = seats;
        this.pricePerSeat = pricePerSeat;
        this.vehicle = vehicle;
    }

    private int seatsLeft() { return seatsTotal - seatsBooked; }

    @Override public double quote(double seats) { return seats * pricePerSeat; }

    @Override
    public void book(double seats) {
        if (seats != Math.floor(seats) || seats < 1)
            throw new IllegalArgumentException("Seats must be a whole number of 1 or more");
        if (seats > seatsLeft())
            throw new IllegalStateException("Only " + seatsLeft() + " seat(s) left on this ride");
        seatsBooked += (int) seats;
    }

    @Override public boolean hasCapacity() { return seatsLeft() > 0; }
    @Override public String getCategory()  { return "Ride Share"; }

    @Override
    public String describe() {
        return String.format(Locale.US, "Seats left: %d of %d  |  Rs.%.2f per seat  |  Vehicle: %s",
            seatsLeft(), seatsTotal, pricePerSeat, vehicle);
    }
}

// ---------- Parcel delivery: sells cargo weight ----------
class ParcelDeliveryTrip extends TripListing {
    private final double maxWeightKg;
    private double bookedKg = 0;
    private final double pricePerKg;

    public ParcelDeliveryTrip(String origin, String destination, LocalDateTime departure,
                              String courier, double maxWeightKg, double pricePerKg) {
        super(origin, destination, departure, courier);
        if (maxWeightKg <= 0) throw new IllegalArgumentException("Capacity must be positive");
        if (pricePerKg <= 0) throw new IllegalArgumentException("Price must be positive");
        this.maxWeightKg = maxWeightKg;
        this.pricePerKg = pricePerKg;
    }

    private double kgLeft() { return maxWeightKg - bookedKg; }

    @Override public double quote(double kg) { return kg * pricePerKg; }

    @Override
    public void book(double kg) {
        if (kg <= 0) throw new IllegalArgumentException("Parcel weight must be positive");
        if (kg > kgLeft())
            throw new IllegalStateException(String.format(Locale.US,
                "Only %.1f kg of space left on this trip", kgLeft()));
        bookedKg += kg;
    }

    @Override public boolean hasCapacity() { return kgLeft() > 0; }
    @Override public String getCategory()  { return "Parcel"; }

    @Override
    public String describe() {
        return String.format(Locale.US, "Space left: %.1f of %.1f kg  |  Rs.%.2f per kg",
            kgLeft(), maxWeightKg, pricePerKg);
    }
}

// ---------- Unified feed ----------
public class TripFeed {
    private final List<TripListing> listings = new ArrayList<>();

    public void publish(TripListing t) {
        listings.add(t);
    }

    // One sorted list containing both kinds of listing
    public List<TripListing> unifiedFeed() {
        List<TripListing> sorted = new ArrayList<>(listings);
        Collections.sort(sorted);
        return sorted;
    }

    public List<TripListing> searchFrom(String origin) {
        return unifiedFeed().stream()
            .filter(t -> t.getOrigin().equalsIgnoreCase(origin.trim()))
            .collect(Collectors.toList());
    }

    public static void print(String title, List<TripListing> items) {
        System.out.println("\n== " + title + " ==");
        if (items.isEmpty()) System.out.println("  (no listings)");
        for (TripListing t : items) {
            System.out.println(t.summary());
            System.out.println("      " + t.describe());
        }
    }

    public static void main(String[] args) {
        TripFeed feed = new TripFeed();

        feed.publish(new RideShareTrip("Chennai", "Bengaluru", LocalDateTime.of(2026, 12, 5, 7, 30),
            "Arjun", "Swift Dzire", 4, 650));
        feed.publish(new RideShareTrip("Chennai", "Puducherry", LocalDateTime.of(2026, 12, 3, 18, 0),
            "Meera", "Innova", 3, 180));
        feed.publish(new ParcelDeliveryTrip("Chennai", "Bengaluru", LocalDateTime.of(2026, 12, 5, 9, 0),
            "Ravi", 20, 25));
        feed.publish(new ParcelDeliveryTrip("Madurai", "Chennai", LocalDateTime.of(2026, 12, 4, 14, 0),
            "Kumar", 50, 18));

        print("Unified feed (sorted by departure)", feed.unifiedFeed());

        // Polymorphic booking: same call, different rules
        List<TripListing> all = feed.unifiedFeed();
        TripListing ride = all.get(0);
        TripListing parcel = all.get(1);

        System.out.println("\n== Bookings ==");
        book(ride, 2);
        book(ride, 3);
        book(parcel, 15);
        book(parcel, 10);

        print("Feed after bookings", feed.unifiedFeed());
        print("Search: from Chennai", feed.searchFrom("Chennai"));
    }

    static void book(TripListing t, double qty) {
        try {
            double cost = t.quote(qty);
            t.book(qty);
            System.out.printf(Locale.US, "Booked %.1f on #%d (%s). Cost Rs.%.2f%n",
                qty, t.getId(), t.getCategory(), cost);
        } catch (IllegalArgumentException | IllegalStateException e) {
            System.out.println("Rejected on #" + t.getId() + ": " + e.getMessage());
        }
    }
}
