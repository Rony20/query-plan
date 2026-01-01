package com.neome.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("NormalizationResult Tests")
class NormalizationResultTest {

    @Test
    @DisplayName("Should create normalization result with all fields")
    void testCreateNormalizationResult() {
        String normalizedQuery = "SELECT * FROM users WHERE id = ?";
        List<ParameterBinding> params = new ArrayList<>();
        params.add(new ParameterBinding(0, 123, ParameterBinding.ParameterType.NUMBER));
        long cacheKey = 12345L;

        NormalizationResult result = new NormalizationResult(normalizedQuery, params);

        assertNotNull(result);
        assertEquals(normalizedQuery, result.getNormalizedQuery());
        assertEquals(params, result.getParameters());
        assertEquals(cacheKey, result.getCacheKey());
    }

    @Test
    @DisplayName("Should handle empty parameter list")
    void testEmptyParameterList() {
        String normalizedQuery = "SELECT * FROM users";
        List<ParameterBinding> params = new ArrayList<>();
        long cacheKey = 12345L;

        NormalizationResult result = new NormalizationResult(normalizedQuery, params);

        assertTrue(result.getParameters().isEmpty());
    }

    @Test
    @DisplayName("Should handle multiple parameters")
    void testMultipleParameters() {
        String normalizedQuery = "SELECT * FROM users WHERE id = ? AND name = ? AND age = ?";
        List<ParameterBinding> params = new ArrayList<>();
        params.add(new ParameterBinding(0, 123, ParameterBinding.ParameterType.NUMBER));
        params.add(new ParameterBinding(1, "John", ParameterBinding.ParameterType.STRING));
        params.add(new ParameterBinding(2, 25, ParameterBinding.ParameterType.NUMBER));
        long cacheKey = 12345L;

        NormalizationResult result = new NormalizationResult(normalizedQuery, params);

        assertEquals(3, result.getParameters().size());
        assertEquals(123, result.getParameters().get(0).getValue());
        assertEquals("John", result.getParameters().get(1).getValue());
        assertEquals(25, result.getParameters().get(2).getValue());
    }

    @Test
    @DisplayName("Should preserve parameter order")
    void testParameterOrder() {
        String normalizedQuery = "SELECT * FROM users WHERE a = ? AND b = ? AND c = ?";
        List<ParameterBinding> params = new ArrayList<>();
        params.add(new ParameterBinding(0, 1, ParameterBinding.ParameterType.NUMBER));
        params.add(new ParameterBinding(1, 2, ParameterBinding.ParameterType.NUMBER));
        params.add(new ParameterBinding(2, 3, ParameterBinding.ParameterType.NUMBER));
        long cacheKey = 12345L;

        NormalizationResult result = new NormalizationResult(normalizedQuery, params);

        assertEquals(1, result.getParameters().get(0).getValue());
        assertEquals(2, result.getParameters().get(1).getValue());
        assertEquals(3, result.getParameters().get(2).getValue());
    }

    @Test
    @DisplayName("Should handle different parameter types")
    void testDifferentParameterTypes() {
        String normalizedQuery = "SELECT * FROM users WHERE id = ? AND name = ? AND email = ?";
        List<ParameterBinding> params = new ArrayList<>();
        params.add(new ParameterBinding(0, 123, ParameterBinding.ParameterType.NUMBER));
        params.add(new ParameterBinding(1, "John", ParameterBinding.ParameterType.STRING));
        params.add(new ParameterBinding(2, null, ParameterBinding.ParameterType.NULL));
        long cacheKey = 12345L;

        NormalizationResult result = new NormalizationResult(normalizedQuery, params);

        assertEquals(ParameterBinding.ParameterType.NUMBER, result.getParameters().get(0).getType());
        assertEquals(ParameterBinding.ParameterType.STRING, result.getParameters().get(1).getType());
        assertEquals(ParameterBinding.ParameterType.NULL, result.getParameters().get(2).getType());
    }

    @Test
    @DisplayName("Should store cache key correctly")
    void testCacheKey() {
        String normalizedQuery = "SELECT * FROM users WHERE id = ?";
        List<ParameterBinding> params = new ArrayList<>();
        long cacheKey = 987654321L;

        NormalizationResult result = new NormalizationResult(normalizedQuery, params);

        assertEquals(987654321L, result.getCacheKey());
    }

    @Test
    @DisplayName("Should handle null normalized query")
    void testNullNormalizedQuery() {
        List<ParameterBinding> params = new ArrayList<>();
        long cacheKey = 12345L;

        NormalizationResult result = new NormalizationResult(null, params);

        assertNull(result.getNormalizedQuery());
    }

    @Test
    @DisplayName("Should handle null parameter list")
    void testNullParameterList() {
        String normalizedQuery = "SELECT * FROM users WHERE id = ?";
        long cacheKey = 12345L;

        NormalizationResult result = new NormalizationResult(normalizedQuery, null);

        assertNull(result.getParameters());
    }

    @Test
    @DisplayName("Should have valid toString representation")
    void testToString() {
        String normalizedQuery = "SELECT * FROM users WHERE id = ?";
        List<ParameterBinding> params = new ArrayList<>();
        params.add(new ParameterBinding(0, 123, ParameterBinding.ParameterType.NUMBER));
        long cacheKey = 12345L;

        NormalizationResult result = new NormalizationResult(normalizedQuery, params);

        String str = result.toString();
        assertNotNull(str);
        assertFalse(str.isEmpty());
    }

    @Test
    @DisplayName("Should handle zero cache key")
    void testZeroCacheKey() {
        String normalizedQuery = "SELECT * FROM users";
        List<ParameterBinding> params = new ArrayList<>();
        long cacheKey = 0L;

        NormalizationResult result = new NormalizationResult(normalizedQuery, params);

        assertEquals(0L, result.getCacheKey());
    }

    @Test
    @DisplayName("Should handle negative cache key")
    void testNegativeCacheKey() {
        String normalizedQuery = "SELECT * FROM users";
        List<ParameterBinding> params = new ArrayList<>();
        long cacheKey = -12345L;

        NormalizationResult result = new NormalizationResult(normalizedQuery, params);

        assertEquals(-12345L, result.getCacheKey());
    }

    @Test
    @DisplayName("Should store complex normalized query")
    void testComplexNormalizedQuery() {
        String complexQuery = "SELECT id, name, email FROM users WHERE age > ? AND status = ? OR role = ?";
        List<ParameterBinding> params = new ArrayList<>();
        params.add(new ParameterBinding(0, 18, ParameterBinding.ParameterType.NUMBER));
        params.add(new ParameterBinding(1, "active", ParameterBinding.ParameterType.STRING));
        params.add(new ParameterBinding(2, "admin", ParameterBinding.ParameterType.STRING));
        long cacheKey = 12345L;

        NormalizationResult result = new NormalizationResult(complexQuery, params);

        assertEquals(complexQuery, result.getNormalizedQuery());
        assertEquals(3, result.getParameters().size());
    }
}
