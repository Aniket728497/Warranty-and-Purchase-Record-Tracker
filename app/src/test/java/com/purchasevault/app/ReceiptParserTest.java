package com.purchasevault.app;

import static org.junit.Assert.assertEquals;

import com.purchasevault.app.models.PurchaseDraft;
import com.purchasevault.app.scanner.ReceiptParser;

import org.junit.Test;

public class ReceiptParserTest {

    @Test
    public void populateFromOcrText_extractsSellerDatePriceAndInvoice() {
        String ocrText = "Best Buy Electronics\n"
                + "Date: 05/12/2026\n"
                + "Invoice No: BBY-2026-88412\n"
                + "Subtotal ₹25,423\n"
                + "Total ₹29,999\n";

        PurchaseDraft draft = new PurchaseDraft();
        ReceiptParser.populateFromOcrText(draft, ocrText);

        assertEquals("Best Buy Electronics", draft.getSeller());
        assertEquals("05-12-2026", draft.getPurchaseDate());
        assertEquals("BBY-2026-88412", draft.getInvoiceNumber());
        assertEquals("₹29,999", draft.getPurchasePrice());
    }

    @Test
    public void populateFromOcrText_handlesEmptyAndNullGracefully() {
        PurchaseDraft draft = new PurchaseDraft();
        ReceiptParser.populateFromOcrText(draft, null);
        ReceiptParser.populateFromOcrText(draft, "   \n  ");

        assertEquals("", draft.getSeller());
        assertEquals("", draft.getPurchaseDate());
        assertEquals("", draft.getPurchasePrice());
        assertEquals("", draft.getInvoiceNumber());
    }
}
