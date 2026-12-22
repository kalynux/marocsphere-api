package ma.marocsphere.modules.favorites.models;

import java.time.Instant;

import ma.marocsphere.core.database.Collections;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;
import org.springframework.data.mongodb.core.mapping.Field;
import org.springframework.data.mongodb.core.mapping.FieldType;

/**
 * A product, experience, artisan or guide a client keeps (3.6): one per client and item. It stays
 * when the item leaves the marketplace; the list then shows it as unavailable.
 */
@Document(Collections.FAVORITES)
public class Favorite {

	@Id
	private String id;

	@Field(targetType = FieldType.OBJECT_ID)
	private String clientId;

	private FavoriteType itemType;

	@Field(targetType = FieldType.OBJECT_ID)
	private String itemId;

	@CreatedDate
	private Instant createdAt;

	public Favorite() {
	}

	public Favorite(String clientId, FavoriteType itemType, String itemId) {
		this.clientId = clientId;
		this.itemType = itemType;
		this.itemId = itemId;
	}

	public String getId() {
		return id;
	}

	public String getClientId() {
		return clientId;
	}

	public FavoriteType getItemType() {
		return itemType;
	}

	public String getItemId() {
		return itemId;
	}

	public Instant getCreatedAt() {
		return createdAt;
	}
}
