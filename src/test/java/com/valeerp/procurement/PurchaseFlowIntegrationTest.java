package com.valeerp.procurement;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.valeerp.integration.InventoryLookupPort;
import com.valeerp.inventory.OperationType;
import com.valeerp.inventory.service.model.InventoryBookRefs;
import com.valeerp.inventory.service.model.InventoryMovement;
import com.valeerp.inventory.service.repository.InventoryMovementRepository;
import com.valeerp.kernel.Money;
import com.valeerp.kernel.idempotency.IdempotencyService;
import com.valeerp.outbox.IntegrationEvents;
import com.valeerp.outbox.OutboxRepository;
import com.valeerp.procurement.PurchaseOrderDtos.PurchaseOrderResponse;
import com.valeerp.procurement.PurchaseOrderDtos.ReceiptLineRequest;
import com.valeerp.procurement.PurchaseOrderDtos.ReceivePurchaseOrderRequest;
import com.valeerp.procurement.VendorBillDtos.CreateVendorBillRequest;
import com.valeerp.procurement.VendorBillDtos.VendorBillResponse;
import com.valeerp.procurement.model.OrderStatus;
import com.valeerp.support.IntegrationTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.context.ApplicationContext;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@AutoConfigureMockMvc
class PurchaseFlowIntegrationTest extends IntegrationTestSupport {

    private static final String ORDERS = "/api/procurement/purchase-orders";
    private static final String BILLS = "/api/procurement/vendor-bills";

    @Autowired private MockMvc mvc;
    @Autowired private ObjectMapper json;
    @Autowired private ApplicationContext context;
    @Autowired private InventoryMovementRepository movements;
    @Autowired private InventoryLookupPort inventory;
    @Autowired private PurchaseApprovalDecisionRepository decisions;
    @Autowired private OutboxRepository outbox;

    private PurchaseFlowFixture fixture;

    @BeforeEach
    void setUp() {
        fixture = PurchaseFlowFixture.create(context);
    }

    @Test
    void purchaseOrderFlowsThroughApprovalReceiptStockAndVendorBill() throws Exception {
        int quantity = PurchaseFlowFixture.QUANTITY;
        Money expected = fixture.unitCost().times(quantity);

        PurchaseOrderResponse order = call(post(ORDERS), fixture.order(), HttpStatus.CREATED, PurchaseOrderResponse.class);
        assertEquals(OrderStatus.BORRADOR.name(), order.status());
        assertEquals(expected, order.totalAmount());

        order = call(post(ORDERS + "/{id}/submit", order.id()), null, HttpStatus.OK, PurchaseOrderResponse.class);
        assertEquals(OrderStatus.PENDIENTE_APROBACION.name(), order.status());

        order = call(post(ORDERS + "/{id}/approve", order.id()), null, HttpStatus.OK, PurchaseOrderResponse.class);
        assertEquals(OrderStatus.PENDIENTE.name(), order.status());
        Long orderId = order.id();
        assertTrue(decisions.findAll().stream().anyMatch(decision -> orderId.equals(decision.getPurchaseOrderId())
                && decision.getOutcome() == PurchaseApprovalDecision.Outcome.APPROVED));

        mvc.perform(body(patch("/api/v1/purchase-orders/{id}/status", orderId),
                        Map.of("status", OrderStatus.CONFIRMADO.name())).with(admin()))
                .andExpect(status().isOk());
        order = call(get(ORDERS + "/{id}", orderId), null, HttpStatus.OK, PurchaseOrderResponse.class);
        assertEquals(OrderStatus.CONFIRMADO.name(), order.status());

        String lot = "L-" + fixture.code();
        ReceivePurchaseOrderRequest receipt = new ReceivePurchaseOrderRequest(fixture.warehouseId(),
                List.of(new ReceiptLineRequest(order.lines().get(0).id(), quantity, lot, null, null)),
                LocalDate.now(), null, null, "GR", "T001", fixture.code(), null, null);
        String key = "receipt-" + fixture.code();
        order = call(post(ORDERS + "/{id}/receive", orderId).header(IdempotencyService.HEADER, key), receipt,
                HttpStatus.OK, PurchaseOrderResponse.class);
        assertEquals(OrderStatus.COMPLETO.name(), order.status());
        assertEquals(quantity, order.lines().get(0).receivedQuantity());
        assertEquals(0, order.totalResidualQuantity());

        mvc.perform(body(post(ORDERS + "/{id}/receive", orderId).header(IdempotencyService.HEADER, key), receipt)
                        .with(admin()))
                .andExpect(status().isOk())
                .andExpect(header().string(IdempotencyService.REPLAY_HEADER, "true"));

        List<InventoryMovement> booked = movements.findByReferenceServiceAndReferenceId(InventoryBookRefs.PROCUREMENT, orderId);
        assertEquals(1, booked.size());
        InventoryMovement movement = booked.get(0);
        assertEquals(OperationType.RECEIPT, movement.getOperationType());
        assertEquals(quantity, movement.getQuantityChange());
        assertEquals(fixture.warehouseId(), movement.getWarehouseId());
        assertEquals(lot, movement.getLotNumber());
        assertEquals(quantity, inventory.onHand(fixture.productId()));

        CreateVendorBillRequest billRequest = new CreateVendorBillRequest(fixture.supplierId(), orderId,
                "F001-" + fixture.code(), LocalDate.now(),
                List.of(new VendorBillDtos.LineRequest(fixture.productId(), "Producto " + fixture.code(), quantity,
                        fixture.unitCost())),
                TAX.id(), null);
        VendorBillResponse bill = call(post(BILLS), billRequest, HttpStatus.CREATED, VendorBillResponse.class);
        assertEquals(VendorBillStatus.BORRADOR.name(), bill.status());
        assertEquals(orderId, bill.purchaseOrderId());
        assertEquals(expected, bill.untaxedAmount());
        assertEquals(expected.times(TAX.rate()), bill.taxAmount());
        assertEquals(expected.plus(expected.times(TAX.rate())), bill.totalAmount());

        bill = call(post(BILLS + "/{id}/post", bill.id()), null, HttpStatus.OK, VendorBillResponse.class);
        assertEquals(VendorBillStatus.CONTABILIZADA.name(), bill.status());
        assertNotNull(bill.accountingStubRef());
        assertTrue(outbox.existsByEventTypeAndAggregateKey(IntegrationEvents.PURCHASE_POSTED, bill.accountingStubRef()));
    }

    @Test
    void roleAloneDoesNotGrantWritePermission() throws Exception {
        mvc.perform(body(post(ORDERS), fixture.order()).with(user(WITHOUT_PERMISSIONS, "ROLE_ADMIN")))
                .andExpect(status().isForbidden());
    }

    private <T> T call(MockHttpServletRequestBuilder request, Object payload, HttpStatus expected, Class<T> type)
            throws Exception {
        MvcResult result = mvc.perform(body(request, payload).with(admin()))
                .andExpect(status().is(expected.value()))
                .andReturn();
        return json.readValue(result.getResponse().getContentAsByteArray(), type);
    }

    private MockHttpServletRequestBuilder body(MockHttpServletRequestBuilder request, Object payload) throws Exception {
        if (payload == null) {
            return request;
        }
        return request.contentType(MediaType.APPLICATION_JSON).content(json.writeValueAsBytes(payload));
    }
}
