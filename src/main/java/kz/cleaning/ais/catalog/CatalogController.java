package kz.cleaning.ais.catalog;

import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/manager")
public class CatalogController {

    private final CatalogService catalogService;

    public CatalogController(CatalogService catalogService) {
        this.catalogService = catalogService;
    }

    @GetMapping("/clients")
    public List<ClientView> listClients() {
        return catalogService.listClients();
    }

    @GetMapping("/clients/{id}")
    public ClientView getClient(@PathVariable Long id) {
        return catalogService.getClient(id);
    }

    @PostMapping("/clients")
    public ResponseEntity<ClientView> createClient(@Valid @RequestBody ClientRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createClient(request));
    }

    @PutMapping("/clients/{id}")
    public ClientView updateClient(@PathVariable Long id, @Valid @RequestBody ClientRequest request) {
        return catalogService.updateClient(id, request);
    }

    @GetMapping("/contracts")
    public List<ContractView> listContracts() {
        return catalogService.listContracts();
    }

    @GetMapping("/contracts/{id}")
    public ContractView getContract(@PathVariable Long id) {
        return catalogService.getContract(id);
    }

    @PostMapping("/contracts")
    public ResponseEntity<ContractView> createContract(@Valid @RequestBody ContractRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createContract(request));
    }

    @PutMapping("/contracts/{id}")
    public ContractView updateContract(@PathVariable Long id, @Valid @RequestBody ContractRequest request) {
        return catalogService.updateContract(id, request);
    }

    @GetMapping("/objects")
    public List<CleaningObjectView> listObjects() {
        return catalogService.listObjects();
    }

    @GetMapping("/objects/{id}")
    public CleaningObjectView getObject(@PathVariable Long id) {
        return catalogService.getObject(id);
    }

    @PostMapping("/objects")
    public ResponseEntity<CleaningObjectView> createObject(@Valid @RequestBody CleaningObjectRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(catalogService.createObject(request));
    }

    @PutMapping("/objects/{id}")
    public CleaningObjectView updateObject(@PathVariable Long id, @Valid @RequestBody CleaningObjectRequest request) {
        return catalogService.updateObject(id, request);
    }
}
