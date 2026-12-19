package anon.ecco.experiment.sample;

import anon.ecco.experiment.utils.Seeds;
import de.ovgu.featureide.fm.core.base.IFeature;
import org.variantsync.vevos.simulation.feature.Variant;
import org.variantsync.vevos.simulation.feature.config.SimpleConfiguration;
import org.variantsync.vevos.simulation.feature.sampling.Sample;
import java.util.*;

/** Same procedure as VEVOS' SimpleSampler, with a fixed seed instead of SecureRandom. */
public class SeededSampler {
    private final int size, min, max;
    public SeededSampler(int size, int min, int max) { this.size = size; this.min = min; this.max = max; }
    public Sample sample(List<IFeature> all) {
        Random random = Seeds.forVariants("variants");
        List<IFeature> features = new ArrayList<>(all);
        if (features.size() > max) { Collections.shuffle(features, random); features = new ArrayList<>(features.subList(0, max)); }
        List<Variant> variants = new ArrayList<>();
        for (int i = 0; i < size; i++) {
            int count = random.nextInt(min, Math.min(max, features.size()));
            variants.add(new Variant("Variant" + i, new SimpleConfiguration(features.subList(0, count).stream().map(IFeature::getName).toList())));
            Collections.shuffle(features, random);
        }
        return new Sample(variants);
    }
}
