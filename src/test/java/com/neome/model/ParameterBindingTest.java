package com.neome.model;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.DisplayName;

import static org.junit.jupiter.api.Assertions.*;

@DisplayName("ParameterBinding Tests")
class ParameterBindingTest {

    @Test
    @DisplayName("Should create NUMBER parameter binding")
    void testCreateNumberParameter() {
        ParameterBinding param = new ParameterBinding(0, 123, ParameterBinding.ParameterType.NUMBER);

        assertEquals(0, param.getPosition());
        assertEquals(123, param.getValue());
        assertEquals(ParameterBinding.ParameterType.NUMBER, param.getType());
    }

    @Test
    @DisplayName("Should create STRING parameter binding")
    void testCreateStringParameter() {
        ParameterBinding param = new ParameterBinding(1, "John", ParameterBinding.ParameterType.STRING);

        assertEquals(1, param.getPosition());
        assertEquals("John", param.getValue());
        assertEquals(ParameterBinding.ParameterType.STRING, param.getType());
    }

    @Test
    @DisplayName("Should create NULL parameter binding")
    void testCreateNullParameter() {
        ParameterBinding param = new ParameterBinding(2, null, ParameterBinding.ParameterType.NULL);

        assertEquals(2, param.getPosition());
        assertNull(param.getValue());
        assertEquals(ParameterBinding.ParameterType.NULL, param.getType());
    }

    @Test
    @DisplayName("Should support decimal numbers")
    void testDecimalNumber() {
        ParameterBinding param = new ParameterBinding(0, 19.99, ParameterBinding.ParameterType.NUMBER);

        assertEquals(19.99, param.getValue());
        assertEquals(ParameterBinding.ParameterType.NUMBER, param.getType());
    }

    @Test
    @DisplayName("Should support negative numbers")
    void testNegativeNumber() {
        ParameterBinding param = new ParameterBinding(0, -50, ParameterBinding.ParameterType.NUMBER);

        assertEquals(-50, param.getValue());
        assertEquals(ParameterBinding.ParameterType.NUMBER, param.getType());
    }

    @Test
    @DisplayName("Should handle string with spaces")
    void testStringWithSpaces() {
        ParameterBinding param = new ParameterBinding(0, "John Doe", ParameterBinding.ParameterType.STRING);

        assertEquals("John Doe", param.getValue());
        assertEquals(ParameterBinding.ParameterType.STRING, param.getType());
    }

    @Test
    @DisplayName("Should compare equal parameter bindings")
    void testEquality() {
        ParameterBinding param1 = new ParameterBinding(0, 123, ParameterBinding.ParameterType.NUMBER);
        ParameterBinding param2 = new ParameterBinding(0, 123, ParameterBinding.ParameterType.NUMBER);

        assertEquals(param1, param2);
        assertEquals(param1.hashCode(), param2.hashCode());
    }

    @Test
    @DisplayName("Should compare unequal parameter bindings with different positions")
    void testInequalityDifferentPositions() {
        ParameterBinding param1 = new ParameterBinding(0, 123, ParameterBinding.ParameterType.NUMBER);
        ParameterBinding param2 = new ParameterBinding(1, 123, ParameterBinding.ParameterType.NUMBER);

        assertNotEquals(param1, param2);
    }

    @Test
    @DisplayName("Should compare unequal parameter bindings with different values")
    void testInequalityDifferentValues() {
        ParameterBinding param1 = new ParameterBinding(0, 123, ParameterBinding.ParameterType.NUMBER);
        ParameterBinding param2 = new ParameterBinding(0, 456, ParameterBinding.ParameterType.NUMBER);

        assertNotEquals(param1, param2);
    }

    @Test
    @DisplayName("Should compare unequal parameter bindings with different types")
    void testInequalityDifferentTypes() {
        ParameterBinding param1 = new ParameterBinding(0, 123, ParameterBinding.ParameterType.NUMBER);
        ParameterBinding param2 = new ParameterBinding(0, "123", ParameterBinding.ParameterType.STRING);

        assertNotEquals(param1, param2);
    }

    @Test
    @DisplayName("Should handle null value equality")
    void testNullValueEquality() {
        ParameterBinding param1 = new ParameterBinding(0, null, ParameterBinding.ParameterType.NULL);
        ParameterBinding param2 = new ParameterBinding(0, null, ParameterBinding.ParameterType.NULL);

        assertEquals(param1, param2);
    }

    @Test
    @DisplayName("Should not equal null")
    void testNotEqualNull() {
        ParameterBinding param = new ParameterBinding(0, 123, ParameterBinding.ParameterType.NUMBER);

        assertNotEquals(null, param);
    }

    @Test
    @DisplayName("Should not equal different class")
    void testNotEqualDifferentClass() {
        ParameterBinding param = new ParameterBinding(0, 123, ParameterBinding.ParameterType.NUMBER);

        assertNotEquals("123", param);
    }

    @Test
    @DisplayName("Should have consistent hashCode for equal objects")
    void testHashCodeConsistency() {
        ParameterBinding param1 = new ParameterBinding(0, "test", ParameterBinding.ParameterType.STRING);
        ParameterBinding param2 = new ParameterBinding(0, "test", ParameterBinding.ParameterType.STRING);

        assertEquals(param1.hashCode(), param2.hashCode());
    }

    @Test
    @DisplayName("Should have valid toString representation")
    void testToString() {
        ParameterBinding param = new ParameterBinding(0, 123, ParameterBinding.ParameterType.NUMBER);

        String str = param.toString();
        assertNotNull(str);
        assertFalse(str.isEmpty());
    }

    @Test
    @DisplayName("Should handle large integers")
    void testLargeInteger() {
        long largeValue = Long.MAX_VALUE;
        ParameterBinding param = new ParameterBinding(0, largeValue, ParameterBinding.ParameterType.NUMBER);

        assertEquals(largeValue, param.getValue());
    }

    @Test
    @DisplayName("Should handle empty string value")
    void testEmptyString() {
        ParameterBinding param = new ParameterBinding(0, "", ParameterBinding.ParameterType.STRING);

        assertEquals("", param.getValue());
        assertEquals(ParameterBinding.ParameterType.STRING, param.getType());
    }

    @Test
    @DisplayName("Should handle special characters in string")
    void testSpecialCharactersInString() {
        String specialChars = "test@#$%^&*()";
        ParameterBinding param = new ParameterBinding(0, specialChars, ParameterBinding.ParameterType.STRING);

        assertEquals(specialChars, param.getValue());
    }
}
