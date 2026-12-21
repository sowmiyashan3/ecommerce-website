package com.mart_clone.payment_service.lambda;

import com.amazonaws.serverless.exceptions.ContainerInitializationException;
import com.amazonaws.serverless.proxy.model.AwsProxyRequest;
import com.amazonaws.serverless.proxy.model.AwsProxyResponse;
import com.amazonaws.serverless.proxy.spring.SpringBootLambdaContainerHandler;
import com.amazonaws.services.lambda.runtime.Context;
import com.amazonaws.services.lambda.runtime.RequestStreamHandler;
import com.mart_clone.payment_service.PaymentServiceApplication;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;

// Lambda entry point, runs the Spring app (SnapStart makes startup fast)
public class StreamLambdaHandler implements RequestStreamHandler {

    private static final SpringBootLambdaContainerHandler<AwsProxyRequest, AwsProxyResponse> HANDLER;

    static {
        try {
            HANDLER = SpringBootLambdaContainerHandler.getAwsProxyHandler(PaymentServiceApplication.class);
            // Strip /api/payments from the path like Tomcat would
            HANDLER.stripBasePath("/api/payments");
        } catch (ContainerInitializationException e) {
            throw new IllegalStateException("Could not start Spring Boot inside Lambda", e);
        }
    }

    @Override
    public void handleRequest(InputStream input, OutputStream output, Context context) throws IOException {
        HANDLER.proxyStream(input, output, context);
    }
}
