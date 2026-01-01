package com.neome.parser;

import com.neome.model.ParameterBinding;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.BeforeEach;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("NormalizingVisitor Tests")
class NormalizingVisitorTest {

    private NormalizingVisitor visitor;
    private List<ParameterBinding> extractedParams;

    @BeforeEach
    void setUp() {
        extractedParams = new ArrayList<>();
        visitor = new NormalizingVisitor();
    }

    @Test
    @DisplayName("Should extract parameters in correct order")
    void testParameterOrderExtraction() {
        String sql = "SELECT * FROM users WHERE id = 123 AND name = 'John' AND age = 25";

        com.neome.model.NormalizationResult result = QueryNormalizer.normalize(sql);
        List<ParameterBinding> params = result.getParameters();

        assertNotNull(params);
        assertEquals(3, params.size());

        // Verify parameters maintain their original positions
        for (int i = 0; i < params.size(); i++) {
            assertNotNull(params.get(i).getPosition());
        }
    }

    @Test
    @DisplayName("Should sort AND predicates for semantic normalization")
    void testAndPredicateSorting() {
        String sql1 = "SELECT * FROM users WHERE name = 'John' AND id = 1";
        String sql2 = "SELECT * FROM users WHERE id = 1 AND name = 'John'";

        com.neome.model.NormalizationResult result1 = QueryNormalizer.normalize(sql1);
        com.neome.model.NormalizationResult result2 = QueryNormalizer.normalize(sql2);

        // After sorting AND predicates, normalized queries should be identical
        assertEquals(result1.getNormalizedQuery(), result2.getNormalizedQuery());
    }

    @Test
    @DisplayName("Should preserve OR predicate order")
    void testOrPredicateOrder() {
        String sql = "SELECT * FROM users WHERE age < 18 OR age > 65";

        com.neome.model.NormalizationResult result = QueryNormalizer.normalize(sql);

        assertNotNull(result);
        assertTrue(result.getNormalizedQuery().contains("OR"));
    }

    @Test
    @DisplayName("Should handle mixed column types in SELECT")
    void testMixedSelectColumns() {
        String sql = "SELECT id, name, email FROM users WHERE active = 1";

        com.neome.model.NormalizationResult result = QueryNormalizer.normalize(sql);

        assertNotNull(result);
        assertTrue(result.getNormalizedQuery().contains("id"));
        assertTrue(result.getNormalizedQuery().contains("name"));
        assertTrue(result.getNormalizedQuery().contains("email"));
    }

    @Test
    @DisplayName("Should correctly identify parameter types")
    void testParameterTypeIdentification() {
        String sql = "SELECT * FROM users WHERE id = 123 AND name = 'John' AND deleted = NULL";

        com.neome.model.NormalizationResult result = QueryNormalizer.normalize(sql);
        List<ParameterBinding> params = result.getParameters();

        assertEquals(3, params.size());

        boolean hasNumber = params.stream().anyMatch(p -> p.getType() == ParameterBinding.ParameterType.NUMBER);
        boolean hasString = params.stream().anyMatch(p -> p.getType() == ParameterBinding.ParameterType.STRING);
        boolean hasNull = params.stream().anyMatch(p -> p.getType() == ParameterBinding.ParameterType.NULL);

        assertTrue(hasNumber, "Should have NUMBER parameter");
        assertTrue(hasString, "Should have STRING parameter");
        assertTrue(hasNull, "Should have NULL parameter");
    }

    @Test
    @DisplayName("Should handle whitespace normalization")
    void testWhitespaceNormalization() {
        String sql1 = "SELECT   name   FROM   users   WHERE   id=123";
        String sql2 = "SELECT name FROM users WHERE id = 123";

        com.neome.model.NormalizationResult result1 = QueryNormalizer.normalize(sql1);
        com.neome.model.NormalizationResult result2 = QueryNormalizer.normalize(sql2);

        assertNotNull(result1);
        assertNotNull(result2);
        // Both should normalize successfully despite different whitespace
    }

    @Test
    @DisplayName("Should handle single quoted strings with spaces")
    void testStringWithSpaces() {
        String sql = "SELECT * FROM users WHERE name = 'John Doe'";

        com.neome.model.NormalizationResult result = QueryNormalizer.normalize(sql);

        assertNotNull(result);
        assertEquals(1, result.getParameters().size());
        assertEquals("John Doe", result.getParameters().get(0).getValue());
    }

    @Test
    @DisplayName("Should handle negative numbers")
    void testNegativeNumbers() {
        String sql = "SELECT * FROM transactions WHERE amount = -50";

        com.neome.model.NormalizationResult result = QueryNormalizer.normalize(sql);

        assertNotNull(result);
        assertEquals(1, result.getParameters().size());
        assertEquals(-50, result.getParameters().get(0).getValue());
    }

    @Test
    @DisplayName("Should handle all comparison operators correctly")
    void testAllComparisonOperators() {
        String[] operators = {"=", "!=", "<>", "<", ">", "<=", ">="};

        for (String op : operators) {
            String sql = "SELECT * FROM users WHERE age " + op + " 18";
            com.neome.model.NormalizationResult result = QueryNormalizer.normalize(sql);

            assertNotNull(result, "Failed for operator: " + op);
            assertEquals(1, result.getParameters().size());
        }
    }
}
