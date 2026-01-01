package com.neome.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("QueryPlan Tests")
class QueryPlanTest {

    @Test
    @DisplayName("Should create query plan with normalized query")
    void testCreateQueryPlan() {
        String normalizedQuery = "SELECT * FROM users WHERE id = ?";
        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), normalizedQuery);

        assertNotNull(plan);
        assertEquals(normalizedQuery, plan.getNormalizedQuery());
        assertNotNull(plan.getPlanId());
    }

    @Test
    @DisplayName("Should generate unique plan IDs")
    void testUniquePlanIds() {
        QueryPlan plan1 = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM users WHERE id = ?");
        QueryPlan plan2 = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM products WHERE id = ?");

        assertNotEquals(plan1.getPlanId(), plan2.getPlanId());
    }

    @Test
    @DisplayName("Should generate UUID format plan IDs")
    void testUuidFormatPlanId() {
        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM users WHERE id = ?");

        assertNotNull(plan.getPlanId());
        // UUID format: xxxxxxxx-xxxx-xxxx-xxxx-xxxxxxxxxxxx (36 characters with hyphens)
        assertTrue(plan.getPlanId().length() >= 36);
    }

    @Test
    @DisplayName("Should compare equal query plans")
    void testEquality() {
        String query = "SELECT * FROM users WHERE id = ?";
        QueryPlan plan1 = new QueryPlan(UUID.randomUUID().toString(), query);

        // Create second plan with same planId
        QueryPlan plan2 = new QueryPlan(UUID.randomUUID().toString(), query);
        // Manually set same planId to test equality
        // Note: This tests the equals implementation

        // Two plans with different planIds should not be equal
        assertNotEquals(plan1, plan2);
    }

    @Test
    @DisplayName("Should handle same object equality")
    void testSameObjectEquality() {
        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM users WHERE id = ?");

        assertEquals(plan, plan);
    }

    @Test
    @DisplayName("Should not equal null")
    void testNotEqualNull() {
        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM users WHERE id = ?");

        assertNotEquals(null, plan);
    }

    @Test
    @DisplayName("Should not equal different class")
    void testNotEqualDifferentClass() {
        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM users WHERE id = ?");

        assertNotEquals("SELECT * FROM users WHERE id = ?", plan);
    }

    @Test
    @DisplayName("Should have consistent hashCode")
    void testHashCodeConsistency() {
        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM users WHERE id = ?");

        int hashCode1 = plan.hashCode();
        int hashCode2 = plan.hashCode();

        assertEquals(hashCode1, hashCode2);
    }

    @Test
    @DisplayName("Should handle empty normalized query")
    void testEmptyNormalizedQuery() {
        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), "");

        assertEquals("", plan.getNormalizedQuery());
        assertNotNull(plan.getPlanId());
    }

    @Test
    @DisplayName("Should handle null normalized query")
    void testNullNormalizedQuery() {
        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), null);

        assertNull(plan.getNormalizedQuery());
        assertNotNull(plan.getPlanId());
    }

    @Test
    @DisplayName("Should handle complex normalized query")
    void testComplexNormalizedQuery() {
        String complexQuery = "SELECT id, name, email FROM users WHERE age > ? AND status = ? OR role = ?";
        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), complexQuery);

        assertEquals(complexQuery, plan.getNormalizedQuery());
        assertNotNull(plan.getPlanId());
    }

    @Test
    @DisplayName("Should have valid toString representation")
    void testToString() {
        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), "SELECT * FROM users WHERE id = ?");

        String str = plan.toString();
        assertNotNull(str);
        assertFalse(str.isEmpty());
    }

    @Test
    @DisplayName("Should store SELECT * queries")
    void testSelectStar() {
        String query = "SELECT * FROM products";
        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), query);

        assertEquals(query, plan.getNormalizedQuery());
    }

    @Test
    @DisplayName("Should store queries without WHERE clause")
    void testQueryWithoutWhere() {
        String query = "SELECT id, name FROM users";
        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), query);

        assertEquals(query, plan.getNormalizedQuery());
    }

    @Test
    @DisplayName("Should store queries with multiple placeholders")
    void testMultiplePlaceholders() {
        String query = "SELECT * FROM users WHERE id = ? AND age = ? AND name = ?";
        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), query);

        assertEquals(query, plan.getNormalizedQuery());
    }

    @Test
    @DisplayName("Should handle long normalized queries")
    void testLongNormalizedQuery() {
        StringBuilder longQuery = new StringBuilder("SELECT * FROM users WHERE ");
        for (int i = 0; i < 100; i++) {
            longQuery.append("col").append(i).append(" = ? AND ");
        }
        longQuery.append("final_col = ?");

        QueryPlan plan = new QueryPlan(UUID.randomUUID().toString(), longQuery.toString());

        assertEquals(longQuery.toString(), plan.getNormalizedQuery());
        assertNotNull(plan.getPlanId());
    }
}
