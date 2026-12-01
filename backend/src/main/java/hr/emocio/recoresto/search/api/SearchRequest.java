package hr.emocio.recoresto.search.api;

/** The user's sentence and, when it is used, the device position. */
public record SearchRequest(String sentence, Position position) {

    public SearchRequest {
        if (sentence == null || sentence.isBlank()) {
            throw new IllegalArgumentException("sentence must not be blank");
        }
        if (sentence.length() > 100) {
            throw new IllegalArgumentException("sentence must not exceed 100 characters");
        }
        if (position != null &&!Position.isValid(position.latitude(), position.longitude())) {
            throw new IllegalArgumentException("position must be a point on Earth");
        }
    }
}
