# ERP Coverage Lab

Protótipo em Java 21 e Spring Boot para consultar a viabilidade de instalação de internet por CEP e número do imóvel. A API encaminha a consulta a um ERP simulado via HTTP. A cobertura é decidida pelo ERP, enquanto a API valida a entrada e traduz indisponibilidade em uma resposta distinta.

## Rodar localmente

Requisitos — JDK 21 e Maven 3.6.3 ou mais recente. Os dois serviços escutam somente no endereço local por padrão.

**Terminal 1 — ERP simulado**

```powershell
java src/main/java/com/pedrooliveira/coverage/simulator/SimulatedErp.java
```

**Terminal 2 — API Spring Boot**

```powershell
mvn spring-boot:run
```

**Terminal 3 — consultar a API**

```powershell
Invoke-WebRequest -SkipHttpErrorCheck -Uri http://127.0.0.1:8080/api/coverage `
  -Method Post -ContentType 'application/json' `
  -Body (@{postalCode = '00000-100'; number = 120} | ConvertTo-Json -Compress) |
  Select-Object StatusCode, Content
```

Use os endereços fictícios abaixo para reproduzir cada cenário.

| CEP | Número | Cenário | Resultado esperado |
| --- | ---: | --- | --- |
| `00000-100` | 120 | Dentro da faixa coberta (100–199) | `200` com `{"covered":true}` |
| `00000-100` | 250 | Fora da faixa coberta | `200` com `{"covered":false}` |
| `00000-900` | 120 | ERP indisponível | `503` com `ERP_UNAVAILABLE` |
| `00000-901` | 120 | Tempo de resposta do ERP excedido | `503` com `ERP_UNAVAILABLE` |
| `00000-902` | 120 | Resposta do ERP sem decisão | `503` com `ERP_UNAVAILABLE` |
| `00000-100` | 0 | Número do imóvel inválido | `400` com `INVALID_ADDRESS` |

As falhas de integração usam `application/problem+json` e omitem o campo `covered`. O cliente pode tratar a consulta como inconclusiva e tentar novamente mais tarde. O CEP pode ser enviado com ou sem hífen. A API normaliza o valor antes da consulta.

## Testes e evidências

```powershell
mvn verify
```

A suíte inicia a API Spring Boot e o simulador em portas locais aleatórias e testa os dois trechos HTTP. Os relatórios do Maven são gravados em `target/surefire-reports/`. Veja a [evidência da execução](docs/evidencias.md) com as respostas HTTP obtidas do JAR empacotado.

## Limites do protótipo

O ERP usa endereços fictícios e uma regra de cobertura fixa. A integração com um ERP real depende do contrato da API, da autenticação e da regra de cobertura da operadora, inclusive do formato de dados de rede se ela usar KMZ. Configure o endereço do ERP com `ERP_BASE_URL` e o limite de conexão e leitura com `ERP_TIMEOUT` (padrão de 750 ms para cada etapa).
