package io.github.piotr_janczukowicz.bitbucket.client;

import static org.assertj.core.api.Assertions.assertThat;

import io.github.piotr_janczukowicz.test.TestClients;
import io.github.piotr_janczukowicz.test.TestHosts;
import io.github.piotr_janczukowicz.test.http.ScriptedTransport;
import io.github.piotr_janczukowicz.testsupport.UnitTest;
import org.junit.jupiter.api.Test;

@UnitTest
class BitbucketCallerTest {

    @Test
    void flavor_shouldReturnTheClientFlavor_whenTheCallerWrapsAClient() {
        final ScriptedTransport cloudScript = ScriptedTransport.replying();
        final ScriptedTransport dataCenterScript = ScriptedTransport.replying();

        final BitbucketFlavor cloud;
        final BitbucketFlavor dataCenter;
        try (BitbucketClient cloudClient = TestClients.client(TestHosts.CLOUD, cloudScript.transport());
                BitbucketClient dataCenterClient =
                        TestClients.client(TestHosts.DATA_CENTER, dataCenterScript.transport())) {
            cloud = BitbucketCaller.of(cloudClient).flavor();
            dataCenter = BitbucketCaller.of(dataCenterClient).flavor();
        }

        assertThat(new BitbucketFlavor[] {cloud, dataCenter})
                .containsExactly(BitbucketFlavor.CLOUD, BitbucketFlavor.DATA_CENTER);
    }
}
