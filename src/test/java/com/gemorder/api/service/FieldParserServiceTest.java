package com.gemorder.api.service;

import com.gemorder.api.model.OrderData;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Unit tests for {@link FieldParserService} using synthetic sample documents.
 */
@SpringBootTest
public class FieldParserServiceTest {

    @Autowired
    private FieldParserService parserService;

    @Test
    public void testParseGeMContractWithTableRow() {
        String rawText = "अनुबंध|Contract\n" +
                "अनुबंध क्रमांक|Contract No: GEMC-000000000000001\n" +
                "अनुबंध तिथि|Generated Date : 15-Jan-2026\n" +
                "बोली/आरए/पीबीपी संख्या|Bid/RA/PBP No.: GEM/2026/B/0000001\n" +
                "खरीद का माध्यम|Procurement Mode: BID/RA\n" +
                "संगठन विवरण|Organisation Details\n" +
                "संगठन का नाम|Organisation Name : Example Engineering Corporation\n" +
                "खरीदार विवरण|Buyer Details\n" +
                "पद|Designation : Procurement Manager\n" +
                "ईमेल आईडी|Email ID : buyer@example.gov.in\n" +
                "जीएसटीआईएन|GSTIN : -\n" +
                "पता|Address : Example Bhavan, Sector 1, New Delhi\n" +
                "भुगतान प्राधिकारी|Paying Authority Details\n" +
                "Role: PAO\n" +
                "Payment Mode: Online\n" +
                "जीएसटीआईएन|GSTIN : 07AAAAA0000A1Z5\n" +
                "विक्रेता विवरण|Seller Details\n" +
                "जेम विक्रेता आईडी|GeM Seller ID : GEMSELLER000123\n" +
                "कंपनी का नाम|Company Name : ACME INDUSTRIAL SUPPLIES PVT LTD\n" +
                "संपर्क नंबर|Contact No. : 09999999999\n" +
                "ईमेल आईडी|Email ID : vendor@example.com\n" +
                "पता| Address :\n" +
                "Plot 10, Industrial Estate,\n" +
                "Example City, MAHARASHTRA-400001\n" +
                "जीएसटीआईएन|GSTIN: 27BBBBB1111B1Z9 (R) , (M)\n" +
                "Consignee Detail\n" +
                "पद| Designation : -\n" +
                "ईमेल आईडी|Email ID : stores.lead@example.org\n" +
                "संपर्क|Contact : 011-22334455\n" +
                "पता|Address : Central Receiving Stores, Example Plant, New Delhi-110001\n" +
                "Product Details\n" +
                "Product Name : INDUSTRIAL GATE VALVE\n" +
                "Brand : SampleBrand\n" +
                "HSN Code: 84810000\n" +
                "20 pieces 1,500\n" +
                "GST (18%) : 4,576.27\n" +
                "ITC on GST Cess 2 (0%) : 0\n" +
                "30,000\n" +
                "कुल ऑर्डर मूल्य |Total Order Value (in INR) 30,000";

        OrderData data = parserService.parse(rawText);

        assertNotNull(data);
        assertEquals("GEMC-000000000000001", data.getOrderInfo().getGemOrderNumber());
        assertEquals("15-Jan-2026", data.getOrderInfo().getOrderDate());
        assertEquals("GEM/2026/B/0000001", data.getOrderInfo().getBidRaNumber());
        assertEquals("BID/RA", data.getOrderInfo().getOrderType());

        assertEquals("Example Engineering Corporation", data.getBuyer().getOrganization());
        assertEquals("07AAAAA0000A1Z5", data.getBuyer().getGstin());
        assertEquals("buyer@example.gov.in", data.getBuyer().getEmail());

        assertEquals("ACME INDUSTRIAL SUPPLIES PVT LTD", data.getSeller().getName());
        assertEquals("27BBBBB1111B1Z9", data.getSeller().getGstin());
        assertEquals("GEMSELLER000123", data.getSeller().getGemId());
        assertEquals("vendor@example.com", data.getSeller().getEmail());

        assertEquals("stores.lead", data.getConsignee().getName());
        assertEquals("stores.lead@example.org", data.getConsignee().getEmail());
        assertTrue(data.getConsignee().getAddress().contains("Central Receiving Stores"));

        assertEquals(1, data.getItems().size());
        OrderData.Item item = data.getItems().get(0);
        assertEquals("INDUSTRIAL GATE VALVE (Brand: SampleBrand)", item.getItemDescription());
        assertEquals("84810000", item.getHsnCode());
        assertEquals("20", item.getQuantity());
        assertEquals("pieces", item.getUnit());
        assertEquals("1,500", item.getUnitPrice());
        assertEquals("30,000", item.getTotalPrice());
        assertEquals("18%", item.getGstRate());
        assertEquals("30,000", data.getFinancials().getTotalAmount());
    }

    @Test
    public void testParseGeMContractWithLabelledFallback() {
        String rawText = "Contract No: GEMC-000000000000002\n" +
                "Generated Date : 10-Jul-2026\n" +
                "Organisation Name : Sample Buyer Org\n" +
                "Company Name : SAMPLE VENDOR LTD\n" +
                "Product Name : INDUSTRIAL PUMP\n" +
                "Brand : NA\n" +
                "Ordered Quantity: 10\n" +
                "Unit: nos\n" +
                "Unit Price (INR): 1,500\n" +
                "Price (Inclusive of all Duties and Taxes in INR): 15,000\n" +
                "GST (18%): 2,288.14\n" +
                "Total Order Value (in INR) 15,000";

        OrderData data = parserService.parse(rawText);
        assertEquals(1, data.getItems().size());
        OrderData.Item item = data.getItems().get(0);
        assertEquals("INDUSTRIAL PUMP", item.getItemDescription());
        assertEquals("10", item.getQuantity());
        assertEquals("nos", item.getUnit());
        assertEquals("1,500", item.getUnitPrice());
        assertEquals("15,000", item.getTotalPrice());
    }

    @Test
    public void testParsePurchaseOrder() {
        String rawText = "PURCHASE ORDER\n" +
                "EXAMPLE HEAVY ENGINEERING LTD., UNIT-1 - 100001\n" +
                "GSTIN NO. 07AAAAA0000A1Z5\n" +
                "PO No. PO123456 Date 15-JAN-26 INDIGENOUS\n" +
                "Vendor Code: V10001\n" +
                "M/S. ACME INDUSTRIAL SUPPLIES PVT LTD\n" +
                "Seller GSTIN: 27BBBBB1111B1Z9\n" +
                "Your offer no GEM/2026/B/0000001 Dated:\n" +
                "GEMC-000000000000001 DATED 15.01.2026\n" +
                "SL MATERIAL CODE QUANTITY UNIT VALUE(RS) LOTRATE(RS) LOT_QUANTITY DELIVERY SCHEDULE\n" +
                " 1 MAT100012345 20.000 NO 30000.00 1500.00 20.000 15/03/26\n" +
                "INDUSTRIAL GATE VALVE IN CARBON STEEL\n" +
                "Total Item Value RS : 30000.00\n" +
                "Net PO Value RS : 30000.00\n" +
                "rupees in words: THIRTY THOUSAND Only";

        OrderData data = parserService.parse(rawText);

        assertNotNull(data);
        assertEquals("GEM/2026/B/0000001", data.getOrderInfo().getGemOrderNumber());
        assertEquals("GEMC-000000000000001", data.getOrderInfo().getContractNumber());
        assertEquals("PO123456", data.getOrderInfo().getGemInvoiceNumber());
        assertEquals("15-JAN-26", data.getOrderInfo().getOrderDate());
        assertEquals("07AAAAA0000A1Z5", data.getBuyer().getGstin());
        assertEquals("ACME INDUSTRIAL SUPPLIES PVT LTD", data.getSeller().getName());
        assertEquals("V10001", data.getSeller().getGemId());
        assertEquals("27BBBBB1111B1Z9", data.getSeller().getGstin());

        assertEquals(1, data.getItems().size());
        OrderData.Item item = data.getItems().get(0);
        assertTrue(item.getItemDescription().contains("INDUSTRIAL GATE VALVE IN CARBON STEEL"));
        assertEquals("20.000", item.getQuantity());
        assertEquals("NO", item.getUnit());
        assertEquals("1500.00", item.getUnitPrice());
        assertEquals("30000.00", item.getTotalPrice());
    }
}
