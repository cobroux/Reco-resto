package hr.emocio.recoresto;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

@SpringBootTest(properties = {"osm.data-file=src/test/resources/osm/opera.geojsonseq.gz",
        "google-places.api-key="})
class RecoRestoApplicationTests {

    @Test
    void contextLoads() {
    }
}
