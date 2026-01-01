package com.neome.parser;

import com.neome.model.NormalizationResult;
import com.neome.model.ParameterBinding;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("QueryNormalizer Tests")
class QueryNormalizerTest {

    @Test
    @DisplayName("Should normalize simple SELECT query with WHERE clause")
    void testSimpleSelectWithWhere() {
        String sql = "SELECT id, name FROM users WHERE id = 123";
        NormalizationResult result = QueryNormalizer.normalize(sql);

        assertNotNull(result);
        assertNotNull(result.getNormalizedQuery());
        assertTrue(result.getNormalizedQuery().contains("?"));
        assertEquals(1, result.getParameters().size());
        assertEquals(123, result.getParameters().get(0).getValue());
    }

    @Test
    @DisplayName("Should normalize SELECT with multiple WHERE conditions using AND")
    void testSelectWithMultipleAndConditions() {
        String sql = "SELECT name FROM users WHERE id = 123 AND age > 18";
        NormalizationResult result = QueryNormalizer.normalize(sql);

        assertNotNull(result);
        assertEquals(2, result.getParameters().size());
        assertTrue(result.getNormalizedQuery().contains("AND"));
    }

    @Test
    @DisplayName("Should normalize SELECT with OR conditions")
    void testSelectWithOrConditions() {
        String sql = "SELECT name FROM users WHERE age < 18 OR age > 65";
        NormalizationResult result = QueryNormalizer.normalize(sql);

        assertNotNull(result);
        assertEquals(2, result.getParameters().size());
        assertTrue(result.getNormalizedQuery().contains("OR"));
    }

    @Test
    @DisplayName("Should extract string parameters correctly")
    void testStringParameterExtraction() {
        String sql = "SELECT * FROM users WHERE name = 'John'";
        NormalizationResult result = QueryNormalizer.normalize(sql);

        assertNotNull(result);
        assertEquals(1, result.getParameters().size());
        ParameterBinding param = result.getParameters().get(0);
        assertEquals("John", param.getValue());
        assertEquals(ParameterBinding.ParameterType.STRING, param.getType());
    }

    @Test
    @DisplayName("Should extract numeric parameters correctly")
    void testNumericParameterExtraction() {
        String sql = "SELECT * FROM users WHERE age = 25";
        NormalizationResult result = QueryNormalizer.normalize(sql);

        assertNotNull(result);
        assertEquals(1, result.getParameters().size());
        ParameterBinding param = result.getParameters().get(0);
        assertEquals(25, param.getValue());
        assertEquals(ParameterBinding.ParameterType.NUMBER, param.getType());
    }

    @Test
    @DisplayName("Should handle NULL values in WHERE clause")
    void testNullValueHandling() {
        String sql = "SELECT * FROM users WHERE email = NULL";
        NormalizationResult result = QueryNormalizer.normalize(sql);

        assertNotNull(result);
        assertEquals(1, result.getParameters().size());
        ParameterBinding param = result.getParameters().get(0);
        assertNull(param.getValue());
        assertEquals(ParameterBinding.ParameterType.NULL, param.getType());
    }

    @Test
    @DisplayName("Should normalize SELECT * query")
    void testSelectStar() {
        String sql = "SELECT * FROM products WHERE price > 100";
        NormalizationResult result = QueryNormalizer.normalize(sql);

        assertNotNull(result);
        assertTrue(result.getNormalizedQuery().contains("*"));
        assertEquals(1, result.getParameters().size());
    }

    @Test
    @DisplayName("Should normalize SELECT without WHERE clause")
    void testSelectWithoutWhere() {
        String sql = "SELECT id, name FROM users";
        NormalizationResult result = QueryNormalizer.normalize(sql);

        assertNotNull(result);
        assertTrue(result.getParameters().isEmpty());
        assertTrue(result.getNormalizedQuery().contains("SELECT"));
    }

    @Test
    @DisplayName("Should handle different comparison operators")
    void testDifferentComparisonOperators() {
        String[] queries = {
            "SELECT * FROM users WHERE age > 18",
            "SELECT * FROM users WHERE age < 65",
            "SELECT * FROM users WHERE age >= 21",
            "SELECT * FROM users WHERE age <= 99",
            "SELECT * FROM users WHERE age != 0",
            "SELECT * FROM users WHERE age <> 0"
        };

        for (String sql : queries) {
            NormalizationResult result = QueryNormalizer.normalize(sql);
            assertNotNull(result, "Failed to normalize: " + sql);
            assertEquals(1, result.getParameters().size());
        }
    }

    @Test
    @DisplayName("Should generate consistent cache keys for semantically equivalent queries")
    void testSemanticEquivalenceCacheKey() {
        String sql1 = "SELECT name FROM users WHERE id = 123 AND age > 18";
        String sql2 = "SELECT name FROM users WHERE age > 18 AND id = 123";

        NormalizationResult result1 = QueryNormalizer.normalize(sql1);
        NormalizationResult result2 = QueryNormalizer.normalize(sql2);

        // Due to AND predicate sorting, these should produce the same normalized query
        assertEquals(result1.getNormalizedQuery(), result2.getNormalizedQuery());
    }

    @Test
    @DisplayName("Should handle case-insensitive keywords")
    void testCaseInsensitiveKeywords() {
        String sql1 = "select name from users where id = 123";
        String sql2 = "SELECT name FROM users WHERE id = 123";

        NormalizationResult result1 = QueryNormalizer.normalize(sql1);
        NormalizationResult result2 = QueryNormalizer.normalize(sql2);

        assertNotNull(result1);
        assertNotNull(result2);
    }

    @Test
    @DisplayName("Should handle decimal numbers")
    void testDecimalNumbers() {
        String sql = "SELECT * FROM products WHERE price = 19.99";
        NormalizationResult result = QueryNormalizer.normalize(sql);

        assertNotNull(result);
        assertEquals(1, result.getParameters().size());
        assertEquals(19.99, result.getParameters().get(0).getValue());
    }

    @Test
    @DisplayName("Should handle complex WHERE clause with mixed AND/OR")
    void testComplexWhereClause() {
        String sql = "SELECT * FROM users WHERE age > 18 AND (status = 'active' OR status = 'pending')";
        NormalizationResult result = QueryNormalizer.normalize(sql);

        assertNotNull(result);
        assertEquals(3, result.getParameters().size());
    }

    @Test
    @DisplayName("Should handle empty parameter list for query without values")
    void testNoParameters() {
        String sql = "SELECT * FROM users";
        NormalizationResult result = QueryNormalizer.normalize(sql);

        assertNotNull(result);
        assertTrue(result.getParameters().isEmpty());
    }

    @Test
    @DisplayName("Should throw exception for invalid SQL syntax")
    void testInvalidSqlSyntax() {
        String sql = "INVALID SQL QUERY";

        assertThrows(Exception.class, () -> {
            QueryNormalizer.normalize(sql);
        });
    }

    @Test
    @DisplayName("Should handle null input")
    void testNullInput() {
        assertThrows(Exception.class, () -> {
            QueryNormalizer.normalize(null);
        });
    }

    @Test
    @DisplayName("Should handle empty string input")
    void testEmptyStringInput() {
        assertThrows(Exception.class, () -> {
            QueryNormalizer.normalize("");
        });
    }

    @ParameterizedTest
    @ValueSource(strings = {
        "SELECT id FROM users WHERE active = 1",
        "SELECT name FROM products WHERE price > 100.50",
        "SELECT * FROM orders WHERE customer_id = 'CUST123'",
        "SELECT email FROM users WHERE verified = NULL"
    })
    @DisplayName("Should normalize various valid SQL queries")
    void testVariousValidQueries(String sql) {
        NormalizationResult result = QueryNormalizer.normalize(sql);
        assertNotNull(result);
        assertNotNull(result.getNormalizedQuery());
        assertNotNull(result.getCacheKey());
    }
}
