package ca.nio.backend.controllers;

import java.net.URI;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import ca.nio.backend.model.BilingualText;
import ca.nio.backend.model.Employee;
import ca.nio.backend.model.LocalizedText;
import ca.nio.backend.model.Product;
import ca.nio.backend.model.ProductOffering;
import ca.nio.backend.model.ServiceType;
import ca.nio.backend.repositories.EmployeeRepository;
import ca.nio.backend.repositories.ProductRepository;
import ca.nio.backend.repositories.ServiceTypeRepository;
import ca.nio.backend.services.ConflictException;
import ca.nio.backend.services.ErrorCode;
import ca.nio.backend.services.InvalidRequestException;
import ca.nio.backend.services.MediaService;
import ca.nio.backend.services.NotFoundException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;

/**
 * Admin management of the shared catalog and employee records. Deleting only deactivates, since past
 * bookings and offerings still point at the row.
 */
@RestController
@RequestMapping("/api/admin")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
public class CatalogAdminController {

    private final ServiceTypeRepository serviceTypes;
    private final ProductRepository products;
    private final EmployeeRepository employees;
    private final MediaService mediaService;

    @GetMapping("/service-types")
    public List<ServiceType> serviceTypes() {
        return serviceTypes.findAll();
    }

    @PostMapping("/service-types")
    @ResponseStatus(HttpStatus.CREATED)
    public ServiceType createServiceType(@Valid @RequestBody ServiceTypeRequest request) {
        ServiceType type = new ServiceType(request.name().text(), text(request.description()),
                text(request.category()));
        if (request.parentIds() != null) {
            type.replaceParents(validParents(null, request.parentIds()));
        }
        return serviceTypes.save(type);
    }

    @PutMapping("/service-types/{id}")
    public ServiceType updateServiceType(@PathVariable UUID id, @Valid @RequestBody ServiceTypeRequest request) {
        ServiceType type = serviceType(id);
        type.setName(request.name().text());
        type.setDescription(text(request.description()));
        type.setCategory(text(request.category()));
        type.setActive(request.active() == null || request.active());
        if (request.parentIds() != null) {
            type.replaceParents(validParents(id, request.parentIds()));
        }
        return serviceTypes.save(type);
    }

    @DeleteMapping("/service-types/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateServiceType(@PathVariable UUID id) {
        ServiceType type = serviceType(id);
        type.setActive(false);
        serviceTypes.save(type);
    }

    /** Every product, including inactive ones, with each employee's price, cost and stock for it. */
    @GetMapping("/products")
    public List<AdminProduct> products() {
        List<Employee> staff = employees.findAll();
        return products.findAll().stream().map(product -> AdminProduct.of(product, staff)).toList();
    }

    @PostMapping("/products")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminProduct createProduct(@Valid @RequestBody ProductRequest request) {
        return AdminProduct.of(products.save(new Product(request.name().text(), text(request.description()),
                request.sku())), List.of());
    }

    @PutMapping("/products/{id}")
    public AdminProduct updateProduct(@PathVariable UUID id, @Valid @RequestBody ProductRequest request) {
        Product product = product(id);
        product.setName(request.name().text());
        product.setDescription(text(request.description()));
        product.setSku(request.sku());
        product.setActive(request.active() == null || request.active());
        return AdminProduct.of(products.save(product), employees.findAll());
    }

    @DeleteMapping("/products/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateProduct(@PathVariable UUID id) {
        Product product = product(id);
        product.setActive(false);
        products.save(product);
    }

    /** Every employee, including deactivated ones. */
    @GetMapping("/employees")
    public List<AdminEmployee> employees() {
        return employees.findAll().stream()
                .sorted(Comparator.comparing(Employee::getDisplayName))
                .map(this::adminEmployee)
                .toList();
    }

    /** Registers a Keycloak user (by subject id) as an employee ahead of their first login. */
    @PostMapping("/employees")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminEmployee createEmployee(@Valid @RequestBody EmployeeRequest request) {
        if (employees.existsById(request.id())) {
            throw new ConflictException(ErrorCode.EMPLOYEE_EXISTS, "Employee " + request.id() + " already exists");
        }
        Employee employee = new Employee(request.id(), request.displayName());
        employee.setBio(text(request.bio()));
        return adminEmployee(employees.save(employee));
    }

    /** Edits an employee's public details; {@code active: true} reactivates a deactivated employee. */
    @PutMapping("/employees/{id}")
    public AdminEmployee updateEmployee(@PathVariable UUID id, @Valid @RequestBody EmployeeUpdateRequest request) {
        Employee employee = employee(id);
        employee.setDisplayName(request.displayName());
        employee.setBio(text(request.bio()));
        employee.setActive(request.active() == null || request.active());
        return adminEmployee(employees.save(employee));
    }

    @DeleteMapping("/employees/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deactivateEmployee(@PathVariable UUID id) {
        Employee employee = employee(id);
        employee.setActive(false);
        employees.save(employee);
    }

    private ServiceType serviceType(UUID id) {
        return serviceTypes.findById(id).orElseThrow(() -> new NotFoundException(ErrorCode.SERVICE_NOT_FOUND, "Service " + id + " not found"));
    }

    /**
     * The parents a treatment may be booked with, checked: they exist, aren't the treatment itself, and keep the
     * catalog one level deep (a parent is never a sub-treatment, and a treatment with sub-treatments gets no parent).
     */
    private Set<UUID> validParents(@Nullable UUID selfId, List<UUID> parentIds) {
        Set<UUID> ids = new LinkedHashSet<>(parentIds);
        if (ids.isEmpty()) {
            return ids;
        }
        if (selfId != null && ids.contains(selfId)) {
            throw new InvalidRequestException(ErrorCode.INVALID_PARENT_SERVICE,
                    "A treatment can't be a sub-treatment of itself");
        }
        if (selfId != null && serviceTypes.hasSubTreatments(selfId)) {
            throw new InvalidRequestException(ErrorCode.HAS_SUB_TREATMENTS,
                    "Service " + selfId + " has sub-treatments, so it can't be one");
        }
        Map<UUID, ServiceType> parents = serviceTypes.findAllById(ids).stream()
                .collect(Collectors.toMap(ServiceType::getId, Function.identity()));
        for (UUID parentId : ids) {
            ServiceType parent = parents.get(parentId);
            if (parent == null) {
                throw new InvalidRequestException(ErrorCode.INVALID_PARENT_SERVICE,
                        "Parent service " + parentId + " doesn't exist");
            }
            if (parent.hasParents()) {
                throw new InvalidRequestException(ErrorCode.PARENT_IS_SUB_TREATMENT,
                        "Service " + parentId + " is a sub-treatment, so it can't be a parent");
            }
        }
        return ids;
    }

    private Employee employee(UUID id) {
        return employees.findById(id).orElseThrow(() -> new NotFoundException(ErrorCode.EMPLOYEE_NOT_FOUND, "Employee " + id + " not found"));
    }

    private AdminEmployee adminEmployee(Employee employee) {
        return AdminEmployee.of(employee, mediaService.url(employee.getPhotoId()));
    }

    private Product product(UUID id) {
        return products.findById(id).orElseThrow(() -> new NotFoundException(ErrorCode.PRODUCT_NOT_FOUND, "Product " + id + " not found"));
    }

    private static @Nullable LocalizedText text(@Nullable LocalizedRequest request) {
        return request == null ? null : request.text();
    }

    static @Nullable BilingualText text(@Nullable BilingualRequest request) {
        return request == null ? null : BilingualText.of(request.en(), request.fr());
    }

    /** Text about an employee, in either language or both; blank in both means none. */
    interface BilingualRequest {

        @Nullable String en();

        @Nullable String fr();

    }

    public record BioRequest(@Size(max = 2000) @Nullable String en, @Size(max = 2000) @Nullable String fr)
            implements BilingualRequest {
    }

    /** Catalog text as an admin enters it; English is required whenever the field is given at all. */
    interface LocalizedRequest {

        String en();

        @Nullable String fr();

        default LocalizedText text() {
            return LocalizedText.of(en(), fr());
        }

    }

    public record LocalizedName(@NotBlank @Size(max = 120) String en, @Size(max = 120) @Nullable String fr)
            implements LocalizedRequest {
    }

    public record LocalizedCategory(@NotBlank @Size(max = 60) String en, @Size(max = 60) @Nullable String fr)
            implements LocalizedRequest {
    }

    public record LocalizedDescription(@NotBlank @Size(max = 5000) String en, @Size(max = 5000) @Nullable String fr)
            implements LocalizedRequest {
    }

    /**
     * {@code parentIds} makes the treatment a sub-treatment of those; on an update, leaving it out keeps the
     * current parents and an empty list clears them.
     */
    public record ServiceTypeRequest(@NotNull @Valid LocalizedName name,
                                     @Nullable @Valid LocalizedDescription description,
                                     @Nullable @Valid LocalizedCategory category, @Nullable Boolean active,
                                     @Nullable @Size(max = 50) List<@NotNull UUID> parentIds) {
    }

    public record ProductRequest(@NotNull @Valid LocalizedName name,
                                 @Nullable @Valid LocalizedDescription description, @NotBlank @Size(max = 60) String sku, @Nullable Boolean active) {
    }

    public record AdminProduct(UUID id, LocalizedText name, @Nullable LocalizedText description, String sku,
                               boolean active, List<AdminProductOffering> offerings) {

        static AdminProduct of(Product product, List<Employee> staff) {
            return new AdminProduct(product.getId(), product.getName(), product.getDescription(), product.getSku(),
                    product.isActive(), staff.stream()
                            .flatMap(e -> e.productOffering(product.getId())
                                    .map(o -> AdminProductOffering.of(e, o))
                                    .stream())
                            .sorted(Comparator.comparing(AdminProductOffering::employeeName))
                            .toList());
        }

    }

    /** One employee's terms for a product, inactive ones included so the admin sees the whole picture. */
    public record AdminProductOffering(UUID employeeId, String employeeName, boolean employeeActive, int priceCents,
                                       int costCents, int quantityOnHand, boolean active) {

        static AdminProductOffering of(Employee employee, ProductOffering offering) {
            return new AdminProductOffering(employee.getId(), employee.getDisplayName(), employee.isActive(),
                    offering.priceCents(), offering.costCents(), offering.quantityOnHand(), offering.active());
        }

    }

    public record EmployeeRequest(@NotNull UUID id, @NotBlank @Size(max = 120) String displayName,
                                  @Nullable @Valid BioRequest bio) {
    }

    public record EmployeeUpdateRequest(@NotBlank @Size(max = 120) String displayName,
                                        @Nullable @Valid BioRequest bio,
                                        @Nullable Boolean active) {
    }

    public record AdminEmployee(UUID id, String displayName, @Nullable BilingualText bio, @Nullable URI photoUrl,
                                boolean active) {

        static AdminEmployee of(Employee employee, @Nullable URI photoUrl) {
            return new AdminEmployee(employee.getId(), employee.getDisplayName(), employee.getBio(), photoUrl,
                    employee.isActive());
        }

    }

}
