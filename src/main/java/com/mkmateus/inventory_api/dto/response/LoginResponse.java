package com.mkmateus.inventory_api.dto.response;

public record LoginResponse(String token, String role, String tenant) {}
