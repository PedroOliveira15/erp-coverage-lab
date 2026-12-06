package com.pedrooliveira.coverage;

import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClientException;

@RestController
class CoverageController {

    private final ErpCoverageClient erp;

    CoverageController(ErpCoverageClient erp) {
        this.erp = erp;
    }

    @PostMapping("/api/coverage")
    CoverageResult lookup(@RequestBody Address address) {
        if (address.postalCode() == null || !address.postalCode().matches("[0-9]{5}-?[0-9]{3}")
                || address.number() == null || address.number() <= 0) {
            throw new InvalidAddressException();
        }

        String postalCode = address.postalCode().replace("-", "");
        return new CoverageResult(erp.covers(postalCode, address.number()));
    }

    @ExceptionHandler(InvalidAddressException.class)
    ProblemDetail invalidAddress() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.BAD_REQUEST, "Informe um CEP de oito dígitos e um número de imóvel positivo.");
        problem.setTitle("Endereço inválido");
        problem.setProperty("code", "INVALID_ADDRESS");
        return problem;
    }

    @ExceptionHandler(RestClientException.class)
    ProblemDetail unavailableErp() {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(
                HttpStatus.SERVICE_UNAVAILABLE, "Não foi possível confirmar a cobertura. Tente novamente mais tarde.");
        problem.setTitle("Consulta de cobertura indisponível");
        problem.setProperty("code", "ERP_UNAVAILABLE");
        return problem;
    }

    record Address(String postalCode, Integer number) {
    }

    record CoverageResult(boolean covered) {
    }

    private static class InvalidAddressException extends RuntimeException {
    }
}
