/**
 * One package per business domain, added in Step 3 of the restructure plan (auth, catalog,
 * orders, …). Each module has the same layout as a wi-mall module:
 *
 * <pre>
 *   modules/&lt;domain&gt;/
 *     controllers/   one controller per audience: ArtisanProductController → /api/artisan/products
 *     services/      business rules; throw AppException for expected failures
 *     repositories/  interface XRepository extends MongoRepository&lt;X, String&gt;
 *     models/        &#64;Document classes (collection names from core.database.Collections)
 *     dto/           request / response records, validated with &#64;Valid
 * </pre>
 */
package ma.marocsphere.modules;
