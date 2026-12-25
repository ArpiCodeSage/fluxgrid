package com.fluxgrid.fluxgrid.failure;

public interface LlmClient {

    // Sends the instructions to an LLM and returns its answer as an LlmVerdict. 
    LlmVerdict complete(String instructions) throws Exception;
}