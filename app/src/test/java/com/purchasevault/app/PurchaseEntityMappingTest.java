package com.purchasevault.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.purchasevault.app.database.entities.PurchaseEntity;
import com.purchasevault.app.models.PurchaseDraft;

import org.junit.Test;

public class PurchaseEntityMappingTest {

    @Test
    public void roundTripMapping_preservesAllFieldsIncludingArchiveAndAttachments() {
        PurchaseDraft original = new PurchaseDraft();
        original.setId("test-id-123");
        original.setProductName("Sony WH-1000XM5");
        original.setCategory("Electronics");
        original.setSeller("Best Buy");
        original.setPurchaseDate("05-12-2026");
        original.setPurchasePrice("₹29,999");
        original.setInvoiceNumber("BBY-2026-88412");
        original.setNotes("Midnight Black");
        original.setReceiptImagePath("/data/user/0/com.purchasevault.app/files/receipts/r1.jpg");
        original.setProductImagePath("/data/user/0/com.purchasevault.app/files/receipts/p1.jpg");
        original.setHasWarranty(true);
        original.setWarrantyProvider("Sony India");
        original.setWarrantyDuration("12 months (1 year)");
        original.setWarrantyStartDate("05-12-2026");
        original.setWarrantyExpirationDate("05-12-2027");
        original.setHasReturn(true);
        original.setReturnCompleted(true);
        original.setReturnPeriod("30 days");
        original.setReturnStartDate("05-12-2026");
        original.setReturnDeadline("04-01-2027");
        original.setArchived(true);

        PurchaseEntity entity = PurchaseEntity.fromDraft(original, 1000L);
        PurchaseDraft restored = entity.toDraft();

        assertEquals("test-id-123", restored.getId());
        assertEquals("Sony WH-1000XM5", restored.getProductName());
        assertEquals("Electronics", restored.getCategory());
        assertEquals("Best Buy", restored.getSeller());
        assertEquals("05-12-2026", restored.getPurchaseDate());
        assertEquals("₹29,999", restored.getPurchasePrice());
        assertEquals("BBY-2026-88412", restored.getInvoiceNumber());
        assertEquals("Midnight Black", restored.getNotes());
        assertEquals(original.getReceiptImagePath(), restored.getReceiptImagePath());
        assertEquals(original.getProductImagePath(), restored.getProductImagePath());
        assertTrue(restored.isHasWarranty());
        assertEquals("Sony India", restored.getWarrantyProvider());
        assertEquals("05-12-2027", restored.getWarrantyExpirationDate());
        assertTrue(restored.isHasReturn());
        assertTrue(restored.isReturnCompleted());
        assertEquals("04-01-2027", restored.getReturnDeadline());
        assertTrue(restored.isArchived());
    }
}
