package ma.marocsphere.core.database;

import java.util.ArrayList;
import java.util.List;

import ma.marocsphere.core.common.FilterChoice;
import org.bson.Document;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.aggregation.Aggregation;
import org.springframework.data.mongodb.core.aggregation.AggregationOperation;
import org.springframework.data.mongodb.core.query.Criteria;

/**
 * The choices a list's filter offers (launch plan P2.8, D-88), counted in the database. Give it the
 * criteria of the list itself, so that no choice leads to an empty page.
 */
public final class FilterChoices {

	private FilterChoices() {
	}

	/** Each value of {@code field}, in order; a field that holds a list counts once per item. */
	public static List<FilterChoice> of(MongoTemplate mongo, Class<?> type, Criteria listed, String field) {
		return count(mongo, type, listed, field, field);
	}

	/**
	 * Values typed by people: those with the same {@code keyField} ({@code NameKey}) are one choice,
	 * shown as most of them write it, in the order of the keys.
	 */
	public static List<FilterChoice> typed(MongoTemplate mongo, Class<?> type, Criteria listed, String field,
			String keyField) {
		return count(mongo, type, listed, field, keyField);
	}

	private static List<FilterChoice> count(MongoTemplate mongo, Class<?> type, Criteria listed, String field,
			String keyField) {
		List<AggregationOperation> stages = new ArrayList<>();
		stages.add(Aggregation.match(listed));
		if (field.equals(keyField)) {
			stages.add(stage("$unwind", "$" + field));
		}
		stages.add(stage("$match", new Document(keyField, new Document("$nin", java.util.Arrays.asList(null, "")))));
		stages.add(stage("$group", new Document("_id", new Document("key", "$" + keyField).append("value", "$" + field))
			.append("count", new Document("$sum", 1))));
		stages.add(stage("$sort", new Document("count", -1).append("_id.value", 1)));
		stages.add(stage("$group", new Document("_id", "$_id.key").append("value", new Document("$first", "$_id.value"))
			.append("count", new Document("$sum", "$count"))));
		stages.add(stage("$sort", new Document("_id", 1)));
		return mongo.aggregate(Aggregation.newAggregation(type, stages), Document.class)
			.getMappedResults()
			.stream()
			.map(d -> new FilterChoice(String.valueOf(d.get("value")), ((Number) d.get("count")).longValue()))
			.toList();
	}

	private static AggregationOperation stage(String operator, Object value) {
		return context -> new Document(operator, value);
	}
}
