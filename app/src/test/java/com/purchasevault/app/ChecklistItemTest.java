package com.purchasevault.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.purchasevault.app.models.ChecklistItem;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

public class ChecklistItemTest {

    @Test
    public void toJsonAndFromJson_roundTripsItems() {
        List<ChecklistItem> input = Arrays.asList(
                new ChecklistItem("Original box", true),
                new ChecklistItem("Accessories packed", false),
                new ChecklistItem("Serial number noted", true)
        );

        String json = ChecklistItem.toJson(input);
        List<ChecklistItem> parsed = ChecklistItem.fromJson(json);

        assertEquals(3, parsed.size());
        assertEquals("Original box", parsed.get(0).getLabel());
        assertTrue(parsed.get(0).isChecked());
        assertEquals("Accessories packed", parsed.get(1).getLabel());
        assertFalse(parsed.get(1).isChecked());
        assertEquals("Serial number noted", parsed.get(2).getLabel());
        assertTrue(parsed.get(2).isChecked());
    }

    @Test
    public void fromJson_handlesEmptyAndMalformedInputs() {
        assertTrue(ChecklistItem.fromJson(null).isEmpty());
        assertTrue(ChecklistItem.fromJson("").isEmpty());
        assertTrue(ChecklistItem.fromJson("not-json").isEmpty());
        assertEquals("", ChecklistItem.toJson(Collections.emptyList()));
    }
}
