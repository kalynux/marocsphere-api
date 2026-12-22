package ma.marocsphere.core.storage;

/**
 * Where uploaded files live: the local disk or Cloudflare R2 ({@code STORAGE_PROVIDER}). Callers
 * keep only the key ({@code products/<id>/<uuid>.jpg}) and ask {@link StoredFiles#url} for the
 * address to show.
 */
public interface FileStorage {

	/** Stores the bytes under the key, replacing any file already there. */
	void put(String key, byte[] bytes, String contentType);

	/** Removes the file; a key with no file is not an error. */
	void delete(String key);
}
