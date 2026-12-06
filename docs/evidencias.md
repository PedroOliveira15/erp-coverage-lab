# Evidências de teste

Execução local em 5 de dezembro de 2026 (horário de Brasília), com Java 21 e Spring Boot 4.0.10. Todos os endereços são fictícios. O ERP executou em um processo separado e recebeu as solicitações da API por HTTP local.

## Testes automatizados

```text
[INFO] Tests run: 6, Failures: 0, Errors: 0, Skipped: 0
[INFO] BUILD SUCCESS
```

O [teste de integração](../src/test/java/com/pedrooliveira/coverage/CoverageIntegrationTest.java) sobe a API e o ERP simulado em portas aleatórias. Execute `mvn verify` e consulte `target/surefire-reports/com.pedrooliveira.coverage.CoverageIntegrationTest.txt` para repetir os testes e inspecionar o relatório do Maven.

## Respostas do JAR empacotado

Após o build, iniciei o JAR da API e o simulador em processos separados e repeti as consultas com `Invoke-WebRequest`. O arquivo [http-responses.json](http-responses.json) contém os corpos recebidos, os tipos de conteúdo e os códigos HTTP.

| Cenário | Requisição (`postalCode` e `number`) | Resposta observada |
| --- | --- | --- |
| Endereço coberto | `00000-100`, `120` | `200`, `{"covered":true}` |
| Endereço fora da cobertura | `00000-100`, `250` | `200`, `{"covered":false}` |
| ERP indisponível | `00000-900`, `120` | `503`, `ERP_UNAVAILABLE` |
| Timeout do ERP | `00000-901`, `120` | `503`, `ERP_UNAVAILABLE` |
| Resposta incompleta do ERP | `00000-902`, `120` | `503`, `ERP_UNAVAILABLE` |
| Endereço inválido | `00000-100`, `0` | `400`, `INVALID_ADDRESS` |

Nos três casos de falha do ERP, a resposta veio com o tipo `application/problem+json` e sem o campo `covered`. O cliente recebe uma consulta inconclusiva e pode tentar novamente.
