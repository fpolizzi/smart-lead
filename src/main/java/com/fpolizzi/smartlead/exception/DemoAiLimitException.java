package com.fpolizzi.smartlead.exception;

/** The demo accounts have used up their AI calls for today. */
public class DemoAiLimitException extends RuntimeException {
    public DemoAiLimitException() {
        super("The demo has used all of its AI requests for today. Please try again tomorrow.");
    }
}
