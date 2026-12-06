package com.pedrooliveira.coverage.simulator;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class SimulatedErp implements AutoCloseable {

    private final HttpServer server;
    private final ExecutorService executor = Executors.newVirtualThreadPerTaskExecutor();

    private SimulatedErp(int port) throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", port), 0);
        server.setExecutor(executor);
        server.createContext("/coverage", SimulatedErp::coverage);
        server.start();
    }

    public static SimulatedErp start(int port) throws IOException {
        return new SimulatedErp(port);
    }

    public static void main(String[] args) throws IOException, InterruptedException {
        int port = args.length == 0 ? 9091 : Integer.parseInt(args[0]);
        try (SimulatedErp erp = start(port)) {
            System.out.println("ERP simulado em " + erp.baseUrl());
            new CountDownLatch(1).await();
        }
    }

    public String baseUrl() {
        return "http://127.0.0.1:" + server.getAddress().getPort();
    }

    @Override
    public void close() {
        server.stop(0);
        executor.shutdownNow();
    }

    private static void coverage(HttpExchange exchange) throws IOException {
        try (exchange) {
            if (!"GET".equals(exchange.getRequestMethod())) {
                exchange.getResponseHeaders().set("Allow", "GET");
                respond(exchange, 405, "{\"error\":\"METHOD_NOT_ALLOWED\"}");
                return;
            }

            String query = exchange.getRequestURI().getQuery();
            Map<String, String> address = query == null ? Map.of() : Stream.of(query.split("&"))
                    .map(parameter -> parameter.split("=", 2))
                    .filter(parameter -> parameter.length == 2)
                    .collect(Collectors.toMap(parameter -> parameter[0], parameter -> parameter[1],
                            (first, ignored) -> first));

            String postalCode = address.getOrDefault("postalCode", "");
            String number = address.getOrDefault("number", "");
            if (!postalCode.matches("[0-9]{8}") || !number.matches("[1-9][0-9]{0,9}")) {
                respond(exchange, 400, "{\"error\":\"INVALID_ADDRESS\"}");
                return;
            }

            switch (postalCode) {
                case "00000900" -> respond(exchange, 503, "{\"error\":\"SIMULATED_OUTAGE\"}");
                case "00000901" -> slowResponse(exchange);
                case "00000902" -> respond(exchange, 200, "{}");
                default -> {
                    long houseNumber = Long.parseLong(number);
                    boolean covered = postalCode.equals("00000100") && houseNumber >= 100 && houseNumber <= 199;
                    respond(exchange, 200, "{\"covered\":" + covered + "}");
                }
            }
        }
    }

    private static void slowResponse(HttpExchange exchange) throws IOException {
        try {
            Thread.sleep(2_500);
            respond(exchange, 200, "{\"covered\":true}");
        } catch (InterruptedException interrupted) {
            Thread.currentThread().interrupt();
        }
    }

    private static void respond(HttpExchange exchange, int status, String body) throws IOException {
        byte[] bytes = body.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().set("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, bytes.length);
        exchange.getResponseBody().write(bytes);
    }
}
