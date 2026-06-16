package com.llmops.auth.service;

import com.llmops.auth.dto.TenantDTO;
import com.llmops.auth.entity.Tenant;
import com.llmops.auth.entity.TenantQuota;
import com.llmops.auth.entity.Workspace;
import com.llmops.auth.repository.TenantQuotaRepository;
import com.llmops.auth.repository.TenantRepository;
import com.llmops.auth.repository.WorkspaceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

/**
 * 多租户管理服务
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class TenantService {

    private final TenantRepository tenantRepository;
    private final TenantQuotaRepository quotaRepository;
    private final WorkspaceRepository workspaceRepository;

    // ==================== 租户管理 ====================

    @Transactional
    public TenantDTO.TenantDetail createTenant(TenantDTO.CreateTenantRequest request) {
        tenantRepository.findByTenantCode(request.getTenantCode()).ifPresent(t -> {
            throw new IllegalArgumentException("Tenant code already exists: " + request.getTenantCode());
        });

        // Validate parent
        if (request.getParentId() != null) {
            Tenant parent = tenantRepository.findById(request.getParentId())
                    .orElseThrow(() -> new IllegalArgumentException("Parent tenant not found: " + request.getParentId()));
            // Validate tier hierarchy: GROUP -> COMPANY -> FACTORY
            if (parent.getTier() != null) {
                String expectedTier = switch (parent.getTier()) {
                    case "GROUP" -> "COMPANY";
                    case "COMPANY" -> "FACTORY";
                    default -> throw new IllegalArgumentException("Cannot create child under " + parent.getTier() + " tier");
                };
                if (request.getTier() != null && !request.getTier().equals(expectedTier)) {
                    throw new IllegalArgumentException("Expected tier " + expectedTier + " under " + parent.getTier());
                }
            }
        }

        Tenant tenant = Tenant.builder()
                .name(request.getName())
                .tenantCode(request.getTenantCode())
                .parentId(request.getParentId())
                .tier(request.getTier() != null ? request.getTier() : "GROUP")
                .status("ACTIVE")
                .contactName(request.getContactName())
                .contactEmail(request.getContactEmail())
                .contactPhone(request.getContactPhone())
                .industry(request.getIndustry())
                .address(request.getAddress())
                .build();
        tenant = tenantRepository.save(tenant);

        // Create default quota
        TenantQuota quota = TenantQuota.builder()
                .tenantId(tenant.getId())
                .maxWorkspaces(10)
                .maxUsers(50)
                .maxEquipment(500)
                .maxStorageMb(10240)
                .maxApiCallsPerDay(100000)
                .currentWorkspaces(0)
                .currentUsers(0)
                .currentEquipment(0)
                .currentStorageMb(0)
                .build();
        quotaRepository.save(quota);

        return toTenantDetail(tenant);
    }

    public List<TenantDTO.TenantSummary> getTenants(UUID parentId, String tier) {
        List<Tenant> tenants;
        if (parentId != null) {
            tenants = tenantRepository.findByParentIdOrderByCreatedAtDesc(parentId);
        } else if (tier != null) {
            tenants = tenantRepository.findByTierOrderByCreatedAtDesc(tier);
        } else {
            // Return top-level tenants (groups)
            tenants = tenantRepository.findByParentIdIsNullOrderByCreatedAtDesc();
        }
        return tenants.stream().map(this::toTenantSummary).collect(Collectors.toList());
    }

    public TenantDTO.TenantDetail getTenantDetail(UUID tenantId) {
        Tenant tenant = findTenantOrFail(tenantId);
        return toTenantDetail(tenant);
    }

    @Transactional
    public TenantDTO.TenantDetail updateTenant(UUID tenantId, TenantDTO.UpdateTenantRequest request) {
        Tenant tenant = findTenantOrFail(tenantId);
        if (request.getName() != null) tenant.setName(request.getName());
        if (request.getStatus() != null) tenant.setStatus(request.getStatus());
        if (request.getContactName() != null) tenant.setContactName(request.getContactName());
        if (request.getContactEmail() != null) tenant.setContactEmail(request.getContactEmail());
        if (request.getContactPhone() != null) tenant.setContactPhone(request.getContactPhone());
        if (request.getIndustry() != null) tenant.setIndustry(request.getIndustry());
        if (request.getAddress() != null) tenant.setAddress(request.getAddress());
        tenant = tenantRepository.save(tenant);
        return toTenantDetail(tenant);
    }

    @Transactional
    public void deleteTenant(UUID tenantId) {
        Tenant tenant = findTenantOrFail(tenantId);
        // Check no children
        long childCount = tenantRepository.countByParentId(tenantId);
        if (childCount > 0) {
            throw new IllegalArgumentException("Cannot delete tenant with child tenants");
        }
        // Check no workspaces
        List<Workspace> workspaces = workspaceRepository.findByTenantId(tenantId);
        if (!workspaces.isEmpty()) {
            throw new IllegalArgumentException("Cannot delete tenant with active workspaces");
        }
        // Delete quota
        quotaRepository.findByTenantId(tenantId).ifPresent(quotaRepository::delete);
        tenantRepository.delete(tenant);
    }

    // ==================== 租户树 ====================

    public TenantDTO.TenantTree getTenantTree(UUID rootTenantId) {
        if (rootTenantId != null) {
            Tenant root = findTenantOrFail(rootTenantId);
            return buildTree(root);
        }
        // Return full tree from all groups
        List<Tenant> groups = tenantRepository.findByParentIdIsNullOrderByCreatedAtDesc();
        if (groups.size() == 1) {
            return buildTree(groups.get(0));
        }
        // Multiple root groups - create virtual root
        TenantDTO.TenantTree virtualRoot = TenantDTO.TenantTree.builder()
                .name("全部租户")
                .tier("ROOT")
                .children(groups.stream().map(this::toTreeItem).collect(Collectors.toList()))
                .build();
        return virtualRoot;
    }

    // ==================== 配额管理 ====================

    public TenantDTO.QuotaInfo getQuota(UUID tenantId) {
        findTenantOrFail(tenantId);
        TenantQuota quota = quotaRepository.findByTenantId(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Quota not found for tenant: " + tenantId));
        return toQuotaInfo(quota);
    }

    @Transactional
    public TenantDTO.QuotaInfo updateQuota(UUID tenantId, TenantDTO.UpdateQuotaRequest request) {
        findTenantOrFail(tenantId);
        TenantQuota quota = quotaRepository.findByTenantId(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Quota not found for tenant: " + tenantId));
        if (request.getMaxWorkspaces() != null) quota.setMaxWorkspaces(request.getMaxWorkspaces());
        if (request.getMaxUsers() != null) quota.setMaxUsers(request.getMaxUsers());
        if (request.getMaxEquipment() != null) quota.setMaxEquipment(request.getMaxEquipment());
        if (request.getMaxStorageMb() != null) quota.setMaxStorageMb(request.getMaxStorageMb());
        if (request.getMaxApiCallsPerDay() != null) quota.setMaxApiCallsPerDay(request.getMaxApiCallsPerDay());
        quota = quotaRepository.save(quota);
        return toQuotaInfo(quota);
    }

    // ==================== Private Helpers ====================

    private Tenant findTenantOrFail(UUID tenantId) {
        return tenantRepository.findById(tenantId)
                .orElseThrow(() -> new IllegalArgumentException("Tenant not found: " + tenantId));
    }

    private TenantDTO.TenantSummary toTenantSummary(Tenant e) {
        long childCount = tenantRepository.countByParentId(e.getId());
        List<Workspace> workspaces = workspaceRepository.findByTenantId(e.getId());
        String parentName = e.getParentId() != null
                ? tenantRepository.findById(e.getParentId()).map(Tenant::getName).orElse(null)
                : null;
        return TenantDTO.TenantSummary.builder()
                .id(e.getId())
                .name(e.getName())
                .tenantCode(e.getTenantCode())
                .parentId(e.getParentId())
                .parentName(parentName)
                .tier(e.getTier())
                .status(e.getStatus())
                .contactName(e.getContactName())
                .industry(e.getIndustry())
                .childCount((int) childCount)
                .workspaceCount(workspaces.size())
                .build();
    }

    private TenantDTO.TenantDetail toTenantDetail(Tenant e) {
        String parentName = e.getParentId() != null
                ? tenantRepository.findById(e.getParentId()).map(Tenant::getName).orElse(null)
                : null;

        // Children
        List<Tenant> children = tenantRepository.findByParentIdOrderByCreatedAtDesc(e.getId());
        List<TenantDTO.TenantSummary> childSummaries = children.stream()
                .map(this::toTenantSummary).collect(Collectors.toList());

        // Workspaces
        List<Workspace> workspaces = workspaceRepository.findByTenantId(e.getId());
        List<TenantDTO.WorkspaceInfo> wsInfos = workspaces.stream()
                .map(w -> TenantDTO.WorkspaceInfo.builder()
                        .id(w.getId()).name(w.getName()).ownerId(w.getOwnerId()).build())
                .collect(Collectors.toList());

        // Quota
        TenantDTO.QuotaInfo quotaInfo = quotaRepository.findByTenantId(e.getId())
                .map(this::toQuotaInfo).orElse(null);

        return TenantDTO.TenantDetail.builder()
                .id(e.getId())
                .name(e.getName())
                .tenantCode(e.getTenantCode())
                .parentId(e.getParentId())
                .parentName(parentName)
                .tier(e.getTier())
                .status(e.getStatus())
                .contactName(e.getContactName())
                .contactEmail(e.getContactEmail())
                .contactPhone(e.getContactPhone())
                .industry(e.getIndustry())
                .address(e.getAddress())
                .settings(e.getSettings())
                .licenseKey(e.getLicenseKey())
                .licenseExpiresAt(e.getLicenseExpiresAt() != null ? e.getLicenseExpiresAt().toString() : null)
                .quota(quotaInfo)
                .children(childSummaries)
                .workspaces(wsInfos)
                .build();
    }

    private TenantDTO.QuotaInfo toQuotaInfo(TenantQuota q) {
        return TenantDTO.QuotaInfo.builder()
                .tenantId(q.getTenantId())
                .maxWorkspaces(q.getMaxWorkspaces())
                .maxUsers(q.getMaxUsers())
                .maxEquipment(q.getMaxEquipment())
                .maxStorageMb(q.getMaxStorageMb())
                .maxApiCallsPerDay(q.getMaxApiCallsPerDay())
                .currentWorkspaces(q.getCurrentWorkspaces())
                .currentUsers(q.getCurrentUsers())
                .currentEquipment(q.getCurrentEquipment())
                .currentStorageMb(q.getCurrentStorageMb())
                .build();
    }

    private TenantDTO.TenantTree toTreeItem(Tenant e) {
        List<Tenant> children = tenantRepository.findByParentIdOrderByCreatedAtDesc(e.getId());
        return TenantDTO.TenantTree.builder()
                .id(e.getId())
                .name(e.getName())
                .tenantCode(e.getTenantCode())
                .tier(e.getTier())
                .children(children.stream().map(this::toTreeItem).collect(Collectors.toList()))
                .build();
    }

    private TenantDTO.TenantTree buildTree(Tenant root) {
        return toTreeItem(root);
    }
}
