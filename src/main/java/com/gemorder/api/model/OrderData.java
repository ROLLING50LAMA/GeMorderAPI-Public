package com.gemorder.api.model;

import java.util.ArrayList;
import java.util.List;

/**
 * Structured representation of an extracted GeM Contract or Purchase Order.
 * Serialized to JSON by Jackson for API responses and downloadable UI exports.
 */
public class OrderData {

    private OrderInfo orderInfo = new OrderInfo();
    private Buyer buyer = new Buyer();
    private Seller seller = new Seller();
    private Consignee consignee = new Consignee();
    private List<Item> items = new ArrayList<>();
    private Financials financials = new Financials();
    private DeliveryTerms deliveryTerms = new DeliveryTerms();
    private String extractionMethod;
    private double confidenceScore;
    private Meta meta = new Meta();

    public OrderInfo getOrderInfo() { return orderInfo; }
    public void setOrderInfo(OrderInfo orderInfo) { this.orderInfo = orderInfo; }

    public Buyer getBuyer() { return buyer; }
    public void setBuyer(Buyer buyer) { this.buyer = buyer; }

    public Seller getSeller() { return seller; }
    public void setSeller(Seller seller) { this.seller = seller; }

    public Consignee getConsignee() { return consignee; }
    public void setConsignee(Consignee consignee) { this.consignee = consignee; }

    public List<Item> getItems() { return items; }
    public void setItems(List<Item> items) { this.items = items; }

    public Financials getFinancials() { return financials; }
    public void setFinancials(Financials financials) { this.financials = financials; }

    public DeliveryTerms getDeliveryTerms() { return deliveryTerms; }
    public void setDeliveryTerms(DeliveryTerms deliveryTerms) { this.deliveryTerms = deliveryTerms; }

    public String getExtractionMethod() { return extractionMethod; }
    public void setExtractionMethod(String extractionMethod) { this.extractionMethod = extractionMethod; }

    public double getConfidenceScore() { return confidenceScore; }
    public void setConfidenceScore(double confidenceScore) { this.confidenceScore = confidenceScore; }

    public Meta getMeta() { return meta; }
    public void setMeta(Meta meta) { this.meta = meta; }

    /**
     * Reference numbers, dates, and procurement mode from the document header.
     */
    public static class OrderInfo {
        private String gemOrderNumber;
        private String bidRaNumber;
        private String gemInvoiceNumber;
        private String gemInvoiceDate;
        private String orderDate;
        private String orderType;
        private String contractNumber;

        public String getGemOrderNumber() { return gemOrderNumber; }
        public void setGemOrderNumber(String v) { this.gemOrderNumber = v; }

        public String getBidRaNumber() { return bidRaNumber; }
        public void setBidRaNumber(String v) { this.bidRaNumber = v; }

        public String getGemInvoiceNumber() { return gemInvoiceNumber; }
        public void setGemInvoiceNumber(String v) { this.gemInvoiceNumber = v; }

        public String getGemInvoiceDate() { return gemInvoiceDate; }
        public void setGemInvoiceDate(String v) { this.gemInvoiceDate = v; }

        public String getOrderDate() { return orderDate; }
        public void setOrderDate(String v) { this.orderDate = v; }

        public String getOrderType() { return orderType; }
        public void setOrderType(String v) { this.orderType = v; }

        public String getContractNumber() { return contractNumber; }
        public void setContractNumber(String v) { this.contractNumber = v; }
    }

    /**
     * Purchasing organization details.
     */
    public static class Buyer {
        private String organization;
        private String gstin;
        private String paoCode;
        private String email;

        public String getOrganization() { return organization; }
        public void setOrganization(String v) { this.organization = v; }

        public String getGstin() { return gstin; }
        public void setGstin(String v) { this.gstin = v; }

        public String getPaoCode() { return paoCode; }
        public void setPaoCode(String v) { this.paoCode = v; }

        public String getEmail() { return email; }
        public void setEmail(String v) { this.email = v; }
    }

    /**
     * Vendor / supplier registered on the GeM portal.
     */
    public static class Seller {
        private String name;
        private String gstin;
        private String gemId;
        private String email;
        private String address;
        private String contactNumber;

        public String getName() { return name; }
        public void setName(String v) { this.name = v; }

        public String getGstin() { return gstin; }
        public void setGstin(String v) { this.gstin = v; }

        public String getGemId() { return gemId; }
        public void setGemId(String v) { this.gemId = v; }

        public String getEmail() { return email; }
        public void setEmail(String v) { this.email = v; }

        public String getAddress() { return address; }
        public void setAddress(String v) { this.address = v; }

        public String getContactNumber() { return contactNumber; }
        public void setContactNumber(String v) { this.contactNumber = v; }
    }

    /**
     * Consignee / physical receiving party.
     */
    public static class Consignee {
        private String name;
        private String address;
        private String email;
        private String contactNumber;

        public String getName() { return name; }
        public void setName(String v) { this.name = v; }

        public String getAddress() { return address; }
        public void setAddress(String v) { this.address = v; }

        public String getEmail() { return email; }
        public void setEmail(String v) { this.email = v; }

        public String getContactNumber() { return contactNumber; }
        public void setContactNumber(String v) { this.contactNumber = v; }
    }

    /**
     * Individual line item in the contract or order.
     */
    public static class Item {
        private String serialNumber;
        private String itemDescription;
        private String hsnCode;
        private String quantity;
        private String unit;
        private String unitPrice;
        private String gstRate;
        private String totalPrice;

        public String getSerialNumber() { return serialNumber; }
        public void setSerialNumber(String v) { this.serialNumber = v; }

        public String getItemDescription() { return itemDescription; }
        public void setItemDescription(String v) { this.itemDescription = v; }

        public String getHsnCode() { return hsnCode; }
        public void setHsnCode(String v) { this.hsnCode = v; }

        public String getQuantity() { return quantity; }
        public void setQuantity(String v) { this.quantity = v; }

        public String getUnit() { return unit; }
        public void setUnit(String v) { this.unit = v; }

        public String getUnitPrice() { return unitPrice; }
        public void setUnitPrice(String v) { this.unitPrice = v; }

        public String getGstRate() { return gstRate; }
        public void setGstRate(String v) { this.gstRate = v; }

        public String getTotalPrice() { return totalPrice; }
        public void setTotalPrice(String v) { this.totalPrice = v; }
    }

    /**
     * Monetary totals and tax breakdown.
     */
    public static class Financials {
        private String baseAmount;
        private String subtotalAmount;
        private String cgstAmount;
        private String sgstAmount;
        private String igstAmount;
        private String totalAmount;
        private String totalAmountInWords;

        public String getBaseAmount() { return baseAmount; }
        public void setBaseAmount(String v) { this.baseAmount = v; }

        public String getSubtotalAmount() { return subtotalAmount; }
        public void setSubtotalAmount(String v) { this.subtotalAmount = v; }

        public String getCgstAmount() { return cgstAmount; }
        public void setCgstAmount(String v) { this.cgstAmount = v; }

        public String getSgstAmount() { return sgstAmount; }
        public void setSgstAmount(String v) { this.sgstAmount = v; }

        public String getIgstAmount() { return igstAmount; }
        public void setIgstAmount(String v) { this.igstAmount = v; }

        public String getTotalAmount() { return totalAmount; }
        public void setTotalAmount(String v) { this.totalAmount = v; }

        public String getTotalAmountInWords() { return totalAmountInWords; }
        public void setTotalAmountInWords(String v) { this.totalAmountInWords = v; }
    }

    /**
     * Delivery schedule, payment terms, and warranty information.
     */
    public static class DeliveryTerms {
        private String deliveryPeriod;
        private String paymentTerms;
        private String warrantyPeriod;

        public String getDeliveryPeriod() { return deliveryPeriod; }
        public void setDeliveryPeriod(String v) { this.deliveryPeriod = v; }

        public String getPaymentTerms() { return paymentTerms; }
        public void setPaymentTerms(String v) { this.paymentTerms = v; }

        public String getWarrantyPeriod() { return warrantyPeriod; }
        public void setWarrantyPeriod(String v) { this.warrantyPeriod = v; }
    }

    /**
     * Processing metadata populated by the server.
     */
    public static class Meta {
        private String originalFilename;
        private String processedAt;
        private long fileSizeBytes;

        public String getOriginalFilename() { return originalFilename; }
        public void setOriginalFilename(String v) { this.originalFilename = v; }

        public String getProcessedAt() { return processedAt; }
        public void setProcessedAt(String v) { this.processedAt = v; }

        public long getFileSizeBytes() { return fileSizeBytes; }
        public void setFileSizeBytes(long v) { this.fileSizeBytes = v; }
    }
}
