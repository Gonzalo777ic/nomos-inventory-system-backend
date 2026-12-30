package com.valeerp.procurement;

import com.valeerp.procurement.model.OrderStatus;
import com.valeerp.procurement.model.PurchaseOrder;
import com.valeerp.procurement.repository.PurchaseOrderRepository;
import com.valeerp.kernel.Actors;
import com.valeerp.kernel.DomainException;
import com.valeerp.kernel.Money;
import com.valeerp.procurement.PurchaseApprovalDtos.DecisionView;
import com.valeerp.procurement.PurchaseApprovalDtos.Inbox;
import com.valeerp.procurement.PurchaseApprovalDtos.LevelRequest;
import com.valeerp.procurement.PurchaseApprovalDtos.LevelView;
import com.valeerp.procurement.PurchaseApprovalDtos.PendingView;
import com.valeerp.procurement.PurchaseApprovalDtos.RoleView;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;

@Service
public class PurchaseApprovalService {

    private final PurchaseApprovalLevelRepository levels;
    private final PurchaseApprovalDecisionRepository decisions;
    private final PurchaseOrderRepository orders;
    private final ProcurementProperties properties;
    private final Clock clock;
    private final ProcurementNotifications notifications;

    public PurchaseApprovalService(PurchaseApprovalLevelRepository levels, PurchaseApprovalDecisionRepository decisions,
                                   PurchaseOrderRepository orders, ProcurementProperties properties, Clock clock,
                                   ProcurementNotifications notifications) {
        this.notifications = notifications;
        this.levels = levels;
        this.decisions = decisions;
        this.orders = orders;
        this.properties = properties;
        this.clock = clock;
    }

    @Transactional
    public void submit(PurchaseOrder order) {
        order.recalculateTotal();
        String currency = order.getTotalAmount().currencyCode();
        Money threshold = policy().entryThreshold(currency, properties.approvalThreshold())
                .orElseThrow(() -> new DomainException("No hay un nivel de aprobación configurado en " + currency));
        order.submit(threshold);
        if (order.getStatus() == OrderStatus.PENDIENTE_APROBACION) {
            notifications.approvalRequested(order);
        }
    }

    @Transactional
    public void decide(PurchaseOrder order, PurchaseApprovalDecision.Outcome outcome) {
        PurchaseApprovalPolicy policy = policy();
        Money total = order.getTotalAmount();
        String levelName = policy.requiredFor(total).map(PurchaseApprovalLevel::getName).orElse(null);
        if (!policy.canDecide(total, authorities())) {
            String role = policy.requiredFor(total).map(level -> level.getApproverRole().label()).orElse("");
            throw new DomainException("Esta orden requiere aprobación del nivel " + levelName + " (" + role + ")");
        }
        if (outcome == PurchaseApprovalDecision.Outcome.APPROVED) {
            order.approve();
        } else {
            order.rejectApproval();
        }
        decisions.save(PurchaseApprovalDecision.of(order.getId(), levelName, outcome, total,
                Actors.current(), Instant.now(clock)));
    }

    @Transactional(readOnly = true)
    public Inbox inbox() {
        PurchaseApprovalPolicy policy = policy();
        Set<String> authorities = authorities();
        List<PendingView> pending = orders.findAllWithSupplierAndDetailsAndProducts().stream()
                .filter(order -> order.getStatus() == OrderStatus.PENDIENTE_APROBACION)
                .sorted(Comparator.comparing(PurchaseOrder::getOrderDate).thenComparing(PurchaseOrder::getId))
                .map(order -> {
                    PurchaseApprovalLevel level = policy.requiredFor(order.getTotalAmount()).orElse(null);
                    return new PendingView(order.getId(), order.getSupplier().getId(), order.getSupplier().getName(),
                            order.getOrderDate(), order.getDeliveryDate(), order.getTotalAmount(),
                            level == null ? null : level.getName(),
                            level == null ? null : level.getApproverRole().label(),
                            policy.canDecide(order.getTotalAmount(), authorities));
                })
                .toList();
        return new Inbox(
                pending,
                policy.levels().stream().map(LevelView::of).toList(),
                Arrays.stream(PurchaseApproverRole.values()).map(role -> new RoleView(role, role.label())).toList(),
                decisions.findTop50ByOrderByDecidedAtDesc().stream().map(DecisionView::of).toList(),
                authorities.contains(PurchaseApproverRole.ROLE_ADMIN.name()));
    }

    @Transactional
    public LevelView createLevel(LevelRequest request) {
        assertUniqueThreshold(null, request.threshold());
        return LevelView.of(levels.save(PurchaseApprovalLevel.create(request.name(), request.threshold(), request.approverRole())));
    }

    @Transactional
    public LevelView updateLevel(Long id, LevelRequest request) {
        PurchaseApprovalLevel level = requireLevel(id);
        assertUniqueThreshold(id, request.threshold());
        level.revise(request.name(), request.threshold(), request.approverRole());
        return LevelView.of(levels.save(level));
    }

    @Transactional
    public void retireLevel(Long id) {
        PurchaseApprovalLevel level = requireLevel(id);
        level.retire(Actors.current(), Instant.now(clock));
        levels.save(level);
    }

    private void assertUniqueThreshold(Long id, Money threshold) {
        boolean taken = levels.findAll().stream()
                .anyMatch(level -> !Objects.equals(level.getId(), id) && level.getThreshold().equals(threshold));
        if (taken) {
            throw new DomainException("Ya existe un nivel de aprobación con ese monto");
        }
    }

    private PurchaseApprovalLevel requireLevel(Long id) {
        return levels.findById(id).orElseThrow(() -> new DomainException("Nivel de aprobación no encontrado"));
    }

    private PurchaseApprovalPolicy policy() {
        return new PurchaseApprovalPolicy(levels.findAll());
    }

    private static Set<String> authorities() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication == null) {
            return Set.of();
        }
        return authentication.getAuthorities().stream().map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
    }
}
