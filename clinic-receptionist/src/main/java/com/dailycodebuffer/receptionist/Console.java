package com.dailycodebuffer.receptionist;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

/** Tiny terminal helper. One shared reader, so the chat loop and the elicitation form don't fight over stdin. */
final class Console {

    static final String RESET = "\u001B[0m";
    static final String BOLD = "\u001B[1m";
    static final String DIM = "\u001B[2m";
    static final String CYAN = "\u001B[36m";
    static final String YELLOW = "\u001B[33m";

    private static final BufferedReader IN = new BufferedReader(new InputStreamReader(System.in));

    private Console() {
    }

    static synchronized String ask(String prompt) {
        System.out.print(prompt);
        System.out.flush();
        try {
            return IN.readLine();
        } catch (IOException e) {
            return null;
        }
    }
}
