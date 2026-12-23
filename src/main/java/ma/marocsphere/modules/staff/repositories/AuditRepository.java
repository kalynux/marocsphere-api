package ma.marocsphere.modules.staff.repositories;

import ma.marocsphere.modules.staff.models.AuditEntry;
import org.springframework.data.mongodb.repository.MongoRepository;

public interface AuditRepository extends MongoRepository<AuditEntry, String> {
}
