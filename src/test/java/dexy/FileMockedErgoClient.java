package org.ergoplatform.appkit;

import okhttp3.HttpUrl;
import okhttp3.mockwebserver.MockResponse;
import okhttp3.mockwebserver.MockWebServer;
import org.ergoplatform.appkit.impl.BlockchainContextBuilderImpl;
import org.ergoplatform.appkit.impl.NodeAndExplorerDataSourceImpl;
import org.ergoplatform.explorer.client.ExplorerApiClient;
import org.ergoplatform.restapi.client.ApiClient;

import java.io.IOException;
import java.util.List;
import java.util.function.Function;

/**
 * MockedRunner using given files to provide BlockchainContext information.
 */

public class FileMockedErgoClient implements org.ergoplatform.appkit.MockedErgoClient, AutoCloseable {
    private final MockWebServer node = new MockWebServer();
    private final MockWebServer explorer = new MockWebServer();
    private BlockchainDataSource source;

    private final List<String> _nodeResponses;
    private final List<String> _explorerResponses;

    public FileMockedErgoClient(List<String> nodeResponses, List<String> explorerResponses) {
        _nodeResponses = nodeResponses;
        _explorerResponses = explorerResponses;
    }

    @Override
    public List<String> getNodeResponses() {
        return _nodeResponses;
    }

    @Override
    public List<String> getExplorerResponses() {
        return _explorerResponses;
    }

    void enqueueResponses(MockWebServer server, List<String> rs) {
        for (String r : rs) {
            server.enqueue(new MockResponse()
                    .addHeader("Content-Type", "application/json; charset=utf-8")
                    .addHeader("Connection", "close")
                    .setBody(r));
        }
    }

    @Override
    public synchronized BlockchainDataSource getDataSource() {
        if (source != null) return source;
        enqueueResponses(node, _nodeResponses);

        enqueueResponses(explorer, _explorerResponses);

        try {
            node.start();
            explorer.start();
        } catch (IOException e) {
            try { close(); } catch (IOException cleanup) { e.addSuppressed(cleanup); }
            throw new ErgoClientException("Cannot start mock servers", e);
        }

        HttpUrl baseUrl = node.url("/");
        ApiClient client = new ApiClient(baseUrl.toString());
        HttpUrl explorerBaseUrl = explorer.url("/");
        ExplorerApiClient explorerClient = new ExplorerApiClient(explorerBaseUrl.toString());

        source = new NodeAndExplorerDataSourceImpl(client, explorerClient);
        return source;
    }

    @Override
    public <T> T execute(Function<BlockchainContext, T> action) {
        try (FileMockedErgoClient scope = new FileMockedErgoClient(_nodeResponses, _explorerResponses)) {
            return action.apply(new BlockchainContextBuilderImpl(scope.getDataSource(), NetworkType.MAINNET).build());
        } catch (IOException e) {
            throw new ErgoClientException("Cannot close mock servers", e);
        }
    }

    @Override
    public void close() throws IOException {
        try {
            explorer.shutdown();
        } finally {
            node.shutdown();
        }
    }
}

