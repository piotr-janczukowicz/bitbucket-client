package io.github.piotr_janczukowicz.bitbucket.client;

import io.github.piotr_janczukowicz.http.testsupport.AbstractRedirectIntegrationTest;
import io.github.piotr_janczukowicz.http.testsupport.WireVendor;

class BitbucketDataCenterRedirectIntegrationTest extends AbstractRedirectIntegrationTest<BitbucketClient> {

    @Override
    protected WireVendor<BitbucketClient> vendor() {
        return BitbucketWireVendor.DATA_CENTER;
    }
}
