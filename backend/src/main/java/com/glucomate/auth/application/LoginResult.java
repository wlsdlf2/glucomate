package com.glucomate.auth.application;

public record LoginResult(TokenPair tokens, boolean newUser) {

}
