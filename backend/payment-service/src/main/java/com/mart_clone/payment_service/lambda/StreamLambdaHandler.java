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

/**
 * Entry point when payment-service runs as an AWS Lambda (handler:
 * com.mart_clone.payment_service.lambda.StreamLambdaHandler::handleRequest).
 *
 * The load balancer sends each HTTP request to Lambda as a JSON event. This class
 * hands it to the normal Spring Boot app (same controllers, security, JPA) and turns
 * the response back into JSON for the load balancer. Locally and in docker compose
 * this class is never used: the app runs with its usual embedded Tomcat.
 *
 * Spring starts in the static block, i.e. during Lambda's "init" phase. With SnapStart,
 * Lambda runs that init once when a new version is published, saves a snapshot of the
 * memory, and starts later instances from the snapshot: ~1 s instead of ~10 s.
 */
public class StreamLambdaHandler implements RequestStreamHandler {

    private static final SpringBootLambdaContainerHandler<AwsProxyRequest, AwsProxyResponse> HANDLER;

    static {
        try {
            HANDLER = SpringBootLambdaContainerHandler.getAwsProxyHandler(PaymentServiceApplication.class);
            // The load balancer forwards the full path (/api/payments/health). With
            // Tomcat, server.servlet.context-path strips /api/payments; here we do it.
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
