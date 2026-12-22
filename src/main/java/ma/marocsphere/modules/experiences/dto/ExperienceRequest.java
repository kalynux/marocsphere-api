package ma.marocsphere.modules.experiences.dto;

import java.util.List;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import ma.marocsphere.modules.experiences.models.ExperienceCategory;
import ma.marocsphere.modules.users.dto.AccountFields;

/**
 * {@code POST} and {@code PUT /api/guide/experiences[/{id}]}. A {@code PUT} replaces the whole
 * experience (images excepted: they have their own routes). A draft may leave out what only
 * publishing needs (city, meeting point, duration, participants, price); the answer's
 * {@code publishProblems} says what is still missing.
 */
public record ExperienceRequest(
		@NotBlank(message = "Title is required") @Size(max = 120, message = "Title is at most 120 characters") String title,
		@Size(max = 5000, message = "Description is at most 5000 characters") String description,
		@NotNull(message = "Category is required") ExperienceCategory category,
		@Size(max = 80, message = "City is at most 80 characters") String city,
		@Size(max = 300, message = "Meeting point is at most 300 characters") String meetingPoint,
		@Min(value = 15, message = "Duration is 15 to 720 minutes") @Max(value = 720, message = "Duration is 15 to 720 minutes") Integer durationMinutes,
		@Size(max = 10, message = "At most 10 languages")
		List<@NotNull(message = "A language cannot be empty") @Pattern(regexp = AccountFields.LANGUAGE, message = "Language must be a tag like fr, en or ar") String> languages,
		@Size(max = 20, message = "At most 20 entries")
		List<@NotBlank(message = "An entry cannot be empty") @Size(max = 200, message = "An entry is at most 200 characters") String> included,
		@Size(max = 20, message = "At most 20 entries")
		List<@NotBlank(message = "An entry cannot be empty") @Size(max = 200, message = "An entry is at most 200 characters") String> notIncluded,
		@Size(max = 5000, message = "Program is at most 5000 characters") String program,
		@Min(value = 1, message = "maxParticipants is 1 to 50") @Max(value = 50, message = "maxParticipants is 1 to 50") Integer maxParticipants,
		@Min(value = 100, message = "Price per person is at least 100 (1.00 MAD)")
		@Max(value = 10_000_000, message = "Price per person is too high") Long pricePerPerson,
		@Min(value = 0, message = "minNoticeHours is 0 to 168") @Max(value = 168, message = "minNoticeHours is 0 to 168") Integer minNoticeHours) {
}
