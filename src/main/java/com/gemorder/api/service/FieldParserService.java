package com.gemorder.api.service;

import com.gemorder.api.model.OrderData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Regex-based parsing engine for bilingual GeM Contract PDFs and Purchase Orders.
 *
 * <p>Organization-specific defaults (buyer name, GSTIN, consignee email domain, and
 * internal PO header keyword) can be customized in {@code application.properties}
 * without modifying source code.
 */
@Service
public class FieldParserService {

    private static final Logger log = LoggerFactory.getLogger(FieldParserService.class);

    private static final String GSTIN_REGEX = "([0-9]{2}[A-Z]{5}[0-9]{4}[A-Z][1-9A-Z]Z[0-9A-Z])";
    private static final String EMAIL_REGEX = "([a-zA-Z0-9._%+\\-]+@[a-zA-Z0-9.\\-]+\\.[a-zA-Z]{2,})";

    @Value("${app.parser.buyer.organization-name:}")
    private String configuredBuyerOrgName;

    @Value("${app.parser.buyer.gstin:}")
    private String configuredBuyerGstin;

    @Value("${app.parser.buyer.consignee-email-domain:}")
    private String configuredConsigneeEmailDomain;

    @Value("${app.parser.buyer.default-consignee-name:Receiving Stores}")
    private String defaultConsigneeName;

    @Value("${app.parser.po.header-keyword:}")
    private String configuredPoHeaderKeyword;

    @Value("${app.parser.po.default-consignee-address:}")
    private String configuredPoDefaultConsigneeAddress;

    public OrderData parse(String rawText) {
        log.info("Parsing raw text ({} chars)", rawText != null ? rawText.length() : 0);
        OrderData data = new OrderData();

        if (rawText == null || rawText.trim().isEmpty()) {
            return data;
        }

        if (isPurchaseOrderDocument(rawText)) {
            log.info("Classified document as: Purchase Order");
            parsePurchaseOrder(rawText, data);
        } else {
            log.info("Classified document as: GeM Contract");
            parseContract(rawText, data);
        }

        return data;
    }

    private boolean isPurchaseOrderDocument(String rawText) {
        String upper = rawText.toUpperCase();
        if (!upper.contains("PURCHASE ORDER")) {
            return false;
        }
        if (configuredPoHeaderKeyword != null && !configuredPoHeaderKeyword.isBlank()) {
            return upper.contains(configuredPoHeaderKeyword.trim().toUpperCase());
        }
        boolean hasGemContractHeader = rawText.contains("Contract No:");
        boolean hasPoMarkers = upper.contains("PO NO") || upper.contains("NET PO VALUE") || upper.contains("VENDOR CODE");
        return !hasGemContractHeader && hasPoMarkers;
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // GeM CONTRACT PARSING
    // ═══════════════════════════════════════════════════════════════════════════

    private void parseContract(String text, OrderData data) {

        // 1. Order Info
        data.getOrderInfo().setGemOrderNumber(
                extractField(text, "Contract\\s*No:\\s*(GEMC-\\d{12,18})")
        );
        data.getOrderInfo().setContractNumber(data.getOrderInfo().getGemOrderNumber());

        data.getOrderInfo().setOrderDate(
                extractField(text, "Generated\\s*Date\\s*[:\\-]?\\s*(\\d{1,2}-[A-Za-z]{3}-\\d{4})")
        );

        data.getOrderInfo().setBidRaNumber(
                extractField(text, "Bid/RA/PBP\\s*No\\.?:?\\s*(GEM/\\d{4}/[A-Z]/\\d+)")
        );

        data.getOrderInfo().setOrderType(
                extractField(text, "Procurement\\s*Mode:\\s*([^\\r\\n|]+)")
        );

        // 2. Buyer Details
        String orgName = extractField(text, "Organisation\\s*Name\\s*:\\s*([^\\r\\n|]+)");
        if (orgName == null && isNonBlank(configuredBuyerOrgName)) {
            orgName = configuredBuyerOrgName.trim();
        }
        data.getBuyer().setOrganization(orgName);

        data.getBuyer().setEmail(
                extractField(text, "Buyer\\s*Details[\\s\\S]{0,300}?Email\\s*ID\\s*:\\s*" + EMAIL_REGEX)
        );

        String buyerGstin = extractField(text, "Payment\\s*Mode\\s*:[\\s\\S]{0,200}?GSTIN\\s*:\\s*" + GSTIN_REGEX);
        if (buyerGstin == null) {
            buyerGstin = extractField(text, "Buyer\\s*Details[\\s\\S]{0,300}?GSTIN\\s*:\\s*" + GSTIN_REGEX);
        }
        if (buyerGstin == null && isNonBlank(configuredBuyerGstin)) {
            buyerGstin = configuredBuyerGstin.trim();
        }
        data.getBuyer().setGstin(buyerGstin);

        String role = extractField(text, "Paying\\s*Authority[\\s\\S]{0,200}?Role\\s*:\\s*([^\\r\\n|]+)");
        data.getBuyer().setPaoCode(role != null ? role : "PAO");

        // 3. Seller Details
        data.getSeller().setGemId(
                extractField(text, "GeM\\s*Seller\\s*ID\\s*:\\s*([A-Z0-9]+)")
        );

        data.getSeller().setName(
                extractField(text, "Company\\s*Name\\s*:\\s*([^\\r\\n|]+)")
        );

        data.getSeller().setContactNumber(
                extractField(text, "Seller\\s*Details[\\s\\S]{0,200}?Contact\\s*No\\.\\s*:\\s*([\\d\\-\\s+]{7,15})")
        );

        data.getSeller().setEmail(
                extractField(text, "Seller\\s*Details[\\s\\S]{0,300}?Email\\s*ID\\s*:\\s*" + EMAIL_REGEX)
        );

        String sellerAddr = extractField(
                text,
                "Seller\\s*Details[\\s\\S]{0,500}?Address\\s*:\\s*([\\s\\S]+?)(?=\\s*(?:GSTIN|MSME|जीएसट|एमएसएमई|पंजीकरण))"
        );
        if (sellerAddr == null) {
            sellerAddr = extractField(
                    text,
                    "Seller\\s*Details[\\s\\S]{0,300}?Email\\s*ID\\s*:[\\s\\S]*?Address\\s*:\\s*([\\s\\S]+?)(?=\\s*(?:GSTIN|MSME|जीएसट|एमएसएमई))"
            );
        }
        if (sellerAddr != null) {
            sellerAddr = sellerAddr.replaceAll("\\r?\\n", " ")
                    .replaceAll(",\\s*-\\s*$", "")
                    .trim();
        }
        data.getSeller().setAddress(sellerAddr);

        String sellerGstin = extractField(
                text,
                "Seller\\s*Details[\\s\\S]{0,600}?GSTIN\\s*:\\s*" + GSTIN_REGEX
        );
        if (sellerGstin == null) {
            sellerGstin = findFirstNonBuyerGstin(text, buyerGstin);
        }
        data.getSeller().setGstin(sellerGstin);

        // 4. Consignee Details
        String consigneeEmailPattern = buildConsigneeEmailPattern();
        String consigneeEmail = extractField(
                text,
                "Consignee\\s*Detail[\\s\\S]{0,400}?Email\\s*ID\\s*:\\s*" + consigneeEmailPattern
        );
        data.getConsignee().setEmail(consigneeEmail);

        String consigneeDesignation = extractField(
                text,
                "Consignee\\s*Detail[\\s\\S]{0,200}?Designation\\s*:\\s*([^\\r\\n|]+)"
        );
        if (consigneeDesignation != null && !consigneeDesignation.equals("-") && !consigneeDesignation.equalsIgnoreCase("NA")) {
            data.getConsignee().setName(consigneeDesignation);
        } else if (consigneeEmail != null) {
            data.getConsignee().setName(consigneeEmail.split("@")[0]);
        } else {
            data.getConsignee().setName(defaultConsigneeName);
        }

        data.getConsignee().setContactNumber(
                extractField(text, "Consignee\\s*Detail[\\s\\S]{0,400}?Contact\\s*:\\s*([\\d\\-\\s+]{7,20})")
        );

        String consAddr = extractField(
                text,
                "Consignee\\s*Detail[\\s\\S]{0,500}?Address\\s*:\\s*([^\\r\\n|]+(?:\\r?\\n(?!(?:Product\\s*Details|Item\\s*Details|GSTIN|उत्पाद))[^\\r\\n|]+){0,2})"
        );
        if (consAddr != null) {
            consAddr = consAddr.replaceAll("\\r?\\n", " ").trim();
        }
        data.getConsignee().setAddress(consAddr);

        // 5. Line Items
        List<OrderData.Item> items = new ArrayList<>();
        OrderData.Item item = new OrderData.Item();
        item.setSerialNumber("1");

        String pName = extractField(text, "Product\\s*Name\\s*:\\s*([^\\r\\n|]+)");
        String pBrand = extractField(text, "Brand\\s*:\\s*([^\\r\\n|]+)");
        if (pName != null) {
            String desc = pName.trim();
            if (pBrand != null && !pBrand.trim().equalsIgnoreCase("NA") && !pBrand.trim().equals("-")) {
                desc += " (Brand: " + pBrand.trim() + ")";
            }
            item.setItemDescription(desc);
        }

        item.setHsnCode(extractField(text, "HSN\\s*Code:\\s*([^\\r\\n|]+)"));

        Pattern tableRowPat = Pattern.compile(
                "^(\\d+(?:\\.\\d+)?)\\s+(pieces|nos|sets?|kg|ltr|mtr|pcs)\\s+([\\d,]+)",
                Pattern.MULTILINE | Pattern.CASE_INSENSITIVE
        );
        Matcher tableRow = tableRowPat.matcher(text);
        if (tableRow.find()) {
            item.setQuantity(tableRow.group(1));
            item.setUnit(tableRow.group(2));
            item.setUnitPrice(tableRow.group(3));
        } else {
            item.setQuantity(extractField(text, "Ordered\\s*Quantity\\s*:\\s*([\\d,\\.]+)"));
            item.setUnit(extractField(text, "^Unit\\s*:\\s*([A-Za-z]+)"));
            item.setUnitPrice(extractField(text, "Unit\\s*Price\\s*(?:\\(INR\\))?\\s*:\\s*([\\d,\\.]+)"));
        }

        item.setGstRate(extractField(text, "GST\\s*\\((\\d+%)\\)"));

        String totalPrice = extractField(text, "ITC on GST Cess 2 \\(0%\\) : 0\\s*\\r?\\n([\\d,]+)");
        if (totalPrice == null) {
            totalPrice = extractField(text, "\\n([\\d,]{5,})\\s*\\r?\\n.*Total Order Value");
        }
        if (totalPrice == null) {
            totalPrice = extractField(text, "Price\\s*\\(Inclusive[^\\)]*\\)\\s*:\\s*([\\d,\\.]+)");
        }
        item.setTotalPrice(totalPrice);

        if (item.getItemDescription() != null || item.getQuantity() != null) {
            items.add(item);
        }
        data.setItems(items);

        // 6. Financials
        String totalAmount = extractField(text, "Total\\s*Order\\s*Value\\s*\\(in\\s*INR\\)\\s*([\\d,]+)");
        if (totalAmount == null) {
            totalAmount = item.getTotalPrice();
        }
        data.getFinancials().setTotalAmount(totalAmount);
        data.getFinancials().setSubtotalAmount(totalAmount);

        data.getFinancials().setIgstAmount(
                extractField(text, "GST\\s*\\(\\d+%\\)\\s*:\\s*([\\d,]+\\.?\\d*)")
        );
        data.getFinancials().setCgstAmount("0");
        data.getFinancials().setSgstAmount("0");
        data.getFinancials().setTotalAmountInWords("N/A — not present in GeM contracts");

        // 7. Delivery & Terms
        Pattern deliveryRowPat = Pattern.compile(
                "[A-Z][\\w\\s]+\\s*-\\s*\\d+\\s+(\\d{2}-[A-Za-z]+-\\d{4})\\s+(\\d{2}-[A-Za-z]+-\\d{4})",
                Pattern.CASE_INSENSITIVE
        );
        Matcher deliveryMatcher = deliveryRowPat.matcher(text);
        if (deliveryMatcher.find()) {
            data.getDeliveryTerms().setDeliveryPeriod(deliveryMatcher.group(2));
        }

        String payTerms = extractField(
                text,
                "Payment\\s*\\r?\\nTimelines:\\s*\\r?\\n([\\s\\S]+?)(?=\\r?\\n[^\\r\\n]{0,5}\\r?\\n|\\r?\\n\"व)"
        );
        if (payTerms == null) {
            payTerms = extractField(
                    text,
                    "Timelines:\\s*\\r?\\n(Payments shall[\\s\\S]+?)(?=\\r?\\n[A-Za-z\"\\u0900-\\u097F]{0,30}\\|)"
            );
        }
        if (payTerms != null) {
            payTerms = payTerms.replaceAll("\\r?\\n", " ").trim();
        }
        data.getDeliveryTerms().setPaymentTerms(payTerms);
        data.getDeliveryTerms().setWarrantyPeriod("N/A — refer to GeM GTC clause 14");
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // PURCHASE ORDER PARSING
    // ═══════════════════════════════════════════════════════════════════════════

    private void parsePurchaseOrder(String text, OrderData data) {
        data.getOrderInfo().setGemOrderNumber(
                extractField(text, "Your\\s*offer\\s*no\\s*(GEM/\\d{4}/[A-Z]/\\d+)")
        );
        data.getOrderInfo().setContractNumber(
                extractField(text, "(GEMC-\\d{12,18})")
        );
        data.getOrderInfo().setGemInvoiceNumber(
                extractField(text, "PO\\s*No\\.?\\s*(\\w+)")
        );
        data.getOrderInfo().setOrderDate(
                extractField(text, "Date\\s+(\\d{2}-[A-Za-z]{3}-\\d{2,4})")
        );
        data.getOrderInfo().setOrderType("Purchase Order");

        String buyerOrg = extractField(text, "PURCHASE\\s*ORDER\\s*\\r?\\n([^\\r\\n]+)");
        if (buyerOrg != null && buyerOrg.toUpperCase().startsWith("PO NO")) {
            buyerOrg = null;
        }
        if (buyerOrg == null && isNonBlank(configuredBuyerOrgName)) {
            buyerOrg = configuredBuyerOrgName.trim();
        }
        data.getBuyer().setOrganization(buyerOrg);

        String buyerGstin = extractField(text, "GSTIN\\s*NO\\.?\\s*" + GSTIN_REGEX);
        if (buyerGstin == null && isNonBlank(configuredBuyerGstin)) {
            buyerGstin = configuredBuyerGstin.trim();
        }
        data.getBuyer().setGstin(buyerGstin);

        if (buyerGstin != null && buyerGstin.length() >= 2) {
            data.getBuyer().setPaoCode(buyerGstin.substring(0, 2));
        }

        data.getSeller().setName(extractField(text, "M/S\\.?\\s*([A-Z][A-Z\\s&\\.]+?)(?=\\r?\\n)"));
        data.getSeller().setGemId(extractField(text, "Vendor\\s*Code\\s*[:\\-]?\\s*([A-Z0-9]+)"));
        data.getSeller().setGstin(findFirstNonBuyerGstin(text, buyerGstin));

        data.getConsignee().setName(defaultConsigneeName);
        String consigneeAddr = extractField(text, "Consignee\\s*Address\\s*[:\\-]?\\s*([^\\r\\n]+)");
        if (consigneeAddr == null && isNonBlank(configuredPoDefaultConsigneeAddress)) {
            consigneeAddr = configuredPoDefaultConsigneeAddress.trim();
        }
        data.getConsignee().setAddress(consigneeAddr);

        List<OrderData.Item> items = new ArrayList<>();
        Pattern poRow = Pattern.compile(
                "^\\s*(\\d+)\\s+([A-Z0-9]{6,16})\\s+(\\d+(?:\\.\\d+)?)\\s+(\\w+)\\s+(\\d+(?:\\.\\d+)?)\\s+(\\d+(?:\\.\\d+)?)\\s+\\d+(?:\\.\\d+)?\\s+(\\d{2}/\\d{2}/\\d{2})",
                Pattern.MULTILINE
        );
        Matcher pm = poRow.matcher(text);
        while (pm.find()) {
            OrderData.Item item = new OrderData.Item();
            item.setSerialNumber(pm.group(1));
            item.setHsnCode(pm.group(2));
            item.setQuantity(pm.group(3));
            item.setUnit(pm.group(4));
            item.setTotalPrice(pm.group(5));
            item.setUnitPrice(pm.group(6));
            item.setGstRate("GST Inclusive");

            int idx = pm.end();
            if (idx < text.length()) {
                String rem = text.substring(idx);
                Pattern descPat = Pattern.compile("^\\s*([A-Z0-9][A-Z0-9\\s\\-/,\\.]+?)\\s*$", Pattern.MULTILINE);
                Matcher dm = descPat.matcher(rem);
                if (dm.find()) {
                    item.setItemDescription(dm.group(1).trim());
                }
            }
            items.add(item);
        }
        data.setItems(items);

        data.getFinancials().setTotalAmount(
                extractField(text, "Net\\s*PO\\s*Value\\s*RS\\s*[:\\-]?\\s*([\\d,\\.]+)")
        );
        data.getFinancials().setSubtotalAmount(
                extractField(text, "Total\\s*Item\\s*Value\\s*RS\\s*[:\\-]?\\s*([\\d,\\.]+)")
        );
        data.getFinancials().setCgstAmount("Included");
        data.getFinancials().setSgstAmount("Included");
        data.getFinancials().setTotalAmountInWords(
                extractField(text, "in\\s*words[:\\-]?\\s*([A-Z][A-Za-z\\s,]+Only)")
        );

        data.getDeliveryTerms().setDeliveryPeriod(extractField(text, "Delivery\\s*Terms?\\s*[:\\-]?\\s*([^\\r\\n]+)"));
        data.getDeliveryTerms().setPaymentTerms(extractField(text, "Payment\\s*[:\\-]?\\s*([^\\r\\n]+)"));
        data.getDeliveryTerms().setWarrantyPeriod(extractField(text, "Guarantee\\s*[:\\-]?\\s*([^\\r\\n]+)"));
    }

    // ═══════════════════════════════════════════════════════════════════════════
    // HELPERS
    // ═══════════════════════════════════════════════════════════════════════════

    private String buildConsigneeEmailPattern() {
        if (isNonBlank(configuredConsigneeEmailDomain)) {
            String domain = Pattern.quote(configuredConsigneeEmailDomain.trim().replaceFirst("^@", ""));
            return "([a-zA-Z0-9._%+\\-]+@" + domain + ")";
        }
        return EMAIL_REGEX;
    }

    private String findFirstNonBuyerGstin(String text, String buyerGstin) {
        String effectiveBuyerGstin = isNonBlank(buyerGstin)
                ? buyerGstin.trim()
                : (isNonBlank(configuredBuyerGstin) ? configuredBuyerGstin.trim() : null);

        Pattern gPat = Pattern.compile(GSTIN_REGEX);
        Matcher gm = gPat.matcher(text);
        while (gm.find()) {
            String candidate = gm.group(1);
            if (!candidate.equalsIgnoreCase(effectiveBuyerGstin)) {
                return candidate;
            }
        }
        return null;
    }

    private static boolean isNonBlank(String value) {
        return value != null && !value.trim().isEmpty();
    }

    private String extractField(String text, String regex) {
        try {
            Pattern p = Pattern.compile(regex, Pattern.CASE_INSENSITIVE | Pattern.MULTILINE);
            Matcher m = p.matcher(text);
            if (m.find()) {
                for (int g = 1; g <= m.groupCount(); g++) {
                    String val = m.group(g);
                    if (val != null && !val.trim().isEmpty()) {
                        return val.trim();
                    }
                }
            }
        } catch (Exception e) {
            log.warn("Regex error [{}]: {}", regex.substring(0, Math.min(40, regex.length())), e.getMessage());
        }
        return null;
    }
}
