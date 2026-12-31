package kz.cleaning.ais.catalog;

import kz.cleaning.ais.common.BadRequestException;
import kz.cleaning.ais.common.NotFoundException;
import kz.cleaning.ais.currency.Currency;
import kz.cleaning.ais.currency.CurrencyRepository;
import kz.cleaning.ais.currency.CurrencyService;
import kz.cleaning.ais.currency.CurrentRate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Service
public class CatalogService {

    private final ClientRepository clientRepository;
    private final ContractRepository contractRepository;
    private final CleaningObjectRepository cleaningObjectRepository;
    private final CurrencyRepository currencyRepository;
    private final CurrencyService currencyService;

    public CatalogService(ClientRepository clientRepository,
                          ContractRepository contractRepository,
                          CleaningObjectRepository cleaningObjectRepository,
                          CurrencyRepository currencyRepository,
                          CurrencyService currencyService) {
        this.clientRepository = clientRepository;
        this.contractRepository = contractRepository;
        this.cleaningObjectRepository = cleaningObjectRepository;
        this.currencyRepository = currencyRepository;
        this.currencyService = currencyService;
    }

    @Transactional(readOnly = true)
    public List<ClientView> listClients() {
        List<Client> clients = clientRepository.findAll();
        clients.sort(Comparator.comparing(Client::getId));
        List<ClientView> result = new ArrayList<>();
        for (Client client : clients) {
            result.add(toClientView(client));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public ClientView getClient(Long id) {
        return toClientView(getClientOrThrow(id));
    }

    @Transactional
    public ClientView createClient(ClientRequest request) {
        String name = requireText(request.getName(), "Имя клиента обязательно");
        Client client = new Client(name, normalizeOptional(request.getPhone()), normalizeOptional(request.getEmail()));
        return toClientView(clientRepository.save(client));
    }

    @Transactional
    public ClientView updateClient(Long id, ClientRequest request) {
        Client client = getClientOrThrow(id);
        client.setName(requireText(request.getName(), "Имя клиента обязательно"));
        client.setPhone(normalizeOptional(request.getPhone()));
        client.setEmail(normalizeOptional(request.getEmail()));
        return toClientView(clientRepository.save(client));
    }

    @Transactional(readOnly = true)
    public List<ContractView> listContracts() {
        List<Contract> contracts = contractRepository.findAll();
        contracts.sort(Comparator.comparing(Contract::getId));
        List<ContractView> result = new ArrayList<>();
        for (Contract contract : contracts) {
            result.add(toContractView(contract));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public ContractView getContract(Long id) {
        return toContractView(getContractOrThrow(id));
    }

    @Transactional
    public ContractView createContract(ContractRequest request) {
        Client client = getClientOrThrow(request.getClientId());
        String number = requireText(request.getNumber(), "Номер договора обязателен");
        if (contractRepository.existsByNumber(number)) {
            throw new BadRequestException("Договор с таким номером уже существует");
        }
        Currency currency = resolveCurrency(request.getCurrencyCode());
        validatePeriod(request.getStartsOn(), request.getEndsOn());
        Contract contract = new Contract(client, number, currency, request.getStartsOn(), request.getEndsOn());
        return toContractView(contractRepository.save(contract));
    }

    @Transactional
    public ContractView updateContract(Long id, ContractRequest request) {
        Contract contract = getContractOrThrow(id);
        Client client = getClientOrThrow(request.getClientId());
        String number = requireText(request.getNumber(), "Номер договора обязателен");
        if (contractRepository.existsByNumberAndIdNot(number, id)) {
            throw new BadRequestException("Договор с таким номером уже существует");
        }
        Currency currency = resolveCurrency(request.getCurrencyCode());
        validatePeriod(request.getStartsOn(), request.getEndsOn());
        contract.setClient(client);
        contract.setNumber(number);
        contract.setCurrency(currency);
        contract.setStartsOn(request.getStartsOn());
        contract.setEndsOn(request.getEndsOn());
        return toContractView(contractRepository.save(contract));
    }

    @Transactional(readOnly = true)
    public List<CleaningObjectView> listObjects() {
        List<CleaningObject> objects = cleaningObjectRepository.findAll();
        objects.sort(Comparator.comparing(CleaningObject::getId));
        List<CleaningObjectView> result = new ArrayList<>();
        for (CleaningObject object : objects) {
            result.add(toObjectView(object));
        }
        return result;
    }

    @Transactional(readOnly = true)
    public CleaningObjectView getObject(Long id) {
        return toObjectView(getObjectOrThrow(id));
    }

    @Transactional
    public CleaningObjectView createObject(CleaningObjectRequest request) {
        Contract contract = getContractOrThrow(request.getContractId());
        String name = requireText(request.getName(), "Название объекта обязательно");
        String address = requireText(request.getAddress(), "Адрес объекта обязателен");
        BigDecimal area = normalizeArea(request.getAreaSqm());
        BigDecimal exitPrice = normalizeExitPrice(request.getExitPrice());
        CleaningObject object = new CleaningObject(contract, name, address, area, exitPrice);
        return toObjectView(cleaningObjectRepository.save(object));
    }

    @Transactional
    public CleaningObjectView updateObject(Long id, CleaningObjectRequest request) {
        CleaningObject object = getObjectOrThrow(id);
        Contract contract = getContractOrThrow(request.getContractId());
        String name = requireText(request.getName(), "Название объекта обязательно");
        String address = requireText(request.getAddress(), "Адрес объекта обязателен");
        BigDecimal area = normalizeArea(request.getAreaSqm());
        BigDecimal exitPrice = normalizeExitPrice(request.getExitPrice());
        boolean reprice = !object.getContract().getId().equals(contract.getId()) ||
                object.getExitPrice().compareTo(exitPrice) != 0;
        object.setContract(contract);
        object.setName(name);
        object.setAddress(address);
        object.setAreaSqm(area);
        if (reprice) object.setExitPrice(exitPrice);
        return toObjectView(cleaningObjectRepository.save(object));
    }

    private Client getClientOrThrow(Long id) {
        if (id == null) {
            throw new BadRequestException("Клиент обязателен");
        }
        return clientRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Клиент не найден: " + id));
    }

    private Contract getContractOrThrow(Long id) {
        if (id == null) {
            throw new BadRequestException("Договор обязателен");
        }
        return contractRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Договор не найден: " + id));
    }

    private CleaningObject getObjectOrThrow(Long id) {
        return cleaningObjectRepository.findById(id)
                .orElseThrow(() -> new NotFoundException("Объект не найден: " + id));
    }

    private Currency resolveCurrency(String rawCode) {
        String code = rawCode == null ? "" : rawCode.trim().toUpperCase();
        if (code.isEmpty()) {
            throw new BadRequestException("Валюта договора обязательна");
        }
        return currencyRepository.findById(code)
                .orElseThrow(() -> new BadRequestException("Валюта не найдена: " + code));
    }

    private void validatePeriod(LocalDate startsOn, LocalDate endsOn) {
        if (startsOn == null) {
            throw new BadRequestException("Дата начала обязательна");
        }
        if (endsOn == null) {
            throw new BadRequestException("Дата окончания обязательна");
        }
        if (endsOn.isBefore(startsOn)) {
            throw new BadRequestException("Дата окончания не может быть раньше даты начала");
        }
    }

    private BigDecimal normalizeArea(BigDecimal value) {
        if (value == null) {
            return null;
        }
        if (value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Площадь должна быть больше нуля");
        }
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() > 2 || stripped.precision() - stripped.scale() > 8) {
            throw new BadRequestException("Площадь: не более 2 знаков после запятой и 8 цифр целой части");
        }
        return stripped.setScale(2, RoundingMode.UNNECESSARY);
    }

    private BigDecimal normalizeExitPrice(BigDecimal value) {
        if (value == null) {
            throw new BadRequestException("Цена выхода обязательна");
        }
        if (value.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BadRequestException("Цена выхода должна быть больше нуля");
        }
        BigDecimal stripped = value.stripTrailingZeros();
        if (stripped.scale() > 2 || stripped.precision() - stripped.scale() > 12) {
            throw new BadRequestException("Цена выхода: не более 2 знаков после запятой и 12 цифр целой части");
        }
        return stripped.setScale(2, RoundingMode.UNNECESSARY);
    }

    private String normalizeOptional(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private String requireText(String value, String message) {
        if (value == null || value.trim().isEmpty()) {
            throw new BadRequestException(message);
        }
        return value.trim();
    }

    private ClientView toClientView(Client client) {
        return new ClientView(client.getId(), client.getName(), client.getPhone(), client.getEmail());
    }

    private ContractView toContractView(Contract contract) {
        Client client = contract.getClient();
        Currency currency = contract.getCurrency();
        long objectCount = cleaningObjectRepository.countByContractId(contract.getId());
        return new ContractView(
                contract.getId(),
                contract.getNumber(),
                client.getId(),
                client.getName(),
                currency.getCode(),
                currency.getSymbol(),
                contract.getStartsOn(),
                contract.getEndsOn(),
                objectCount
        );
    }

    private CleaningObjectView toObjectView(CleaningObject object) {
        Contract contract = object.getContract();
        Client client = contract.getClient();
        Currency currency = currencyRepository.findById(object.getPriceCurrency()).orElseThrow();
        String currencyCode = currency.getCode();
        BigDecimal exitPrice = object.getExitPrice().setScale(2, RoundingMode.HALF_UP);

        CurrentRate rate = currencyService.currentRate(currencyCode);
        boolean rateSet = rate.rateSet();
        BigDecimal rubPerUnit;
        BigDecimal rubEquivalent;
        String rateNote;
        LocalDateTime rateEffectiveAt;
        if (rateSet) {
            rubPerUnit = rate.rubPerUnit();
            rubEquivalent = exitPrice.multiply(rubPerUnit).setScale(2, RoundingMode.HALF_UP);
            rateNote = null;
            rateEffectiveAt = rate.effectiveAt();
        } else {
            rubPerUnit = null;
            rubEquivalent = null;
            rateNote = "Курс " + currencyCode + " не задан — эквивалент в RUB недоступен";
            rateEffectiveAt = null;
        }

        return new CleaningObjectView(
                object.getId(),
                object.getName(),
                object.getAddress(),
                object.getAreaSqm(),
                contract.getId(),
                contract.getNumber(),
                contract.getStartsOn(),
                contract.getEndsOn(),
                client.getId(),
                client.getName(),
                client.getPhone(),
                client.getEmail(),
                currencyCode,
                currency.getSymbol(),
                exitPrice,
                rateSet,
                rubPerUnit,
                rubEquivalent,
                rateNote,
                rateEffectiveAt
        );
    }
}
