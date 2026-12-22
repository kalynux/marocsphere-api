package ma.marocsphere.modules.bookings.repositories;

import ma.marocsphere.modules.bookings.models.Reservation;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface ReservationRepository extends MongoRepository<Reservation, String> {
}
