package com.avinash.llm.service;

import com.avinash.llm.model.Sentiment;
import com.avinash.llm.model.SummaryResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SummaryResponseValidatorTest {

    private SummaryResponseValidator validator;

    @BeforeEach
    void setUp() {
        validator = new SummaryResponseValidator(new ObjectMapper());
    }

    @Test
    void acceptsWellFormedJson() {
        String raw = "{\"summary\": \"A clear summary.\", \"sentiment\": \"POSITIVE\", "
                + "\"keywords\": [\"java\", \"spring\", \"web\"]}";

        SummaryResponse result = validator.validate(raw);

        assertEquals("A clear summary.", result.getSummary());
        assertEquals(Sentiment.POSITIVE, result.getSentiment());
        assertEquals(3, result.getKeywords().size());
    }

    @Test
    void stripsMarkdownCodeFences() {
        String raw = "```json\n{\"summary\": \"x\", \"sentiment\": \"NEUTRAL\", "
                + "\"keywords\": [\"a\", \"b\", \"c\"]}\n```";

        SummaryResponse result = validator.validate(raw);

        assertEquals(Sentiment.NEUTRAL, result.getSentiment());
    }

    @Test
    void extractsJsonEmbeddedInProse() {
        String raw = "Sure! Here is the summary you asked for: "
                + "{\"summary\": \"y\", \"sentiment\": \"NEGATIVE\", \"keywords\": [\"a\", \"b\", \"c\"]} "
                + "Let me know if you need more.";

        SummaryResponse result = validator.validate(raw);

        assertEquals(Sentiment.NEGATIVE, result.getSentiment());
    }

    @Test
    void normalizesLowercaseSentiment() {
        String raw = "{\"summary\": \"x\", \"sentiment\": \"positive\", \"keywords\": [\"a\", \"b\", \"c\"]}";

        SummaryResponse result = validator.validate(raw);

        assertEquals(Sentiment.POSITIVE, result.getSentiment());
    }

    @Test
    void rejectsNonJson() {
        SchemaValidationException ex = assertThrows(SchemaValidationException.class,
                () -> validator.validate("I'm sorry, I cannot do that."));
        assertTrue(ex.getMessage().toLowerCase().contains("json"));
    }

    @Test
    void rejectsMalformedJson() {
        assertThrows(SchemaValidationException.class,
                () -> validator.validate("{\"summary\": \"x\", \"sentiment\": }"));
    }

    @Test
    void rejectsInvalidSentimentValue() {
        String raw = "{\"summary\": \"x\", \"sentiment\": \"HAPPY\", \"keywords\": [\"a\", \"b\", \"c\"]}";

        SchemaValidationException ex = assertThrows(SchemaValidationException.class,
                () -> validator.validate(raw));
        assertTrue(ex.getMessage().contains("sentiment"));
    }

    @Test
    void rejectsMissingSummary() {
        String raw = "{\"sentiment\": \"NEUTRAL\", \"keywords\": [\"a\", \"b\", \"c\"]}";

        SchemaValidationException ex = assertThrows(SchemaValidationException.class,
                () -> validator.validate(raw));
        assertTrue(ex.getMessage().contains("summary"));
    }

    @Test
    void rejectsBlankSummary() {
        String raw = "{\"summary\": \"   \", \"sentiment\": \"NEUTRAL\", \"keywords\": [\"a\", \"b\", \"c\"]}";

        assertThrows(SchemaValidationException.class, () -> validator.validate(raw));
    }

    @Test
    void rejectsTooFewKeywords() {
        String raw = "{\"summary\": \"x\", \"sentiment\": \"NEUTRAL\", \"keywords\": [\"a\", \"b\"]}";

        SchemaValidationException ex = assertThrows(SchemaValidationException.class,
                () -> validator.validate(raw));
        assertTrue(ex.getMessage().contains("keywords"));
    }

    @Test
    void rejectsTooManyKeywords() {
        String raw = "{\"summary\": \"x\", \"sentiment\": \"NEUTRAL\", "
                + "\"keywords\": [\"a\", \"b\", \"c\", \"d\", \"e\", \"f\"]}";

        assertThrows(SchemaValidationException.class, () -> validator.validate(raw));
    }

    @Test
    void rejectsKeywordsNotArray() {
        String raw = "{\"summary\": \"x\", \"sentiment\": \"NEUTRAL\", \"keywords\": \"a, b, c\"}";

        assertThrows(SchemaValidationException.class, () -> validator.validate(raw));
    }

    @Test
    void rejectsNonStringKeywordElements() {
        String raw = "{\"summary\": \"x\", \"sentiment\": \"NEUTRAL\", \"keywords\": [\"a\", 2, \"c\"]}";

        assertThrows(SchemaValidationException.class, () -> validator.validate(raw));
    }

    @Test
    void rejectsEmptyInput() {
        assertThrows(SchemaValidationException.class, () -> validator.validate("   "));
    }
}
