package dev.anya.themenuworks.bootstrap;

import cpw.mods.jarhandling.JarContents;
import cpw.mods.niofs.union.UnionFileSystem;
import net.neoforged.neoforgespi.ILaunchContext;
import net.neoforged.neoforgespi.locating.IDiscoveryPipeline;
import net.neoforged.neoforgespi.locating.IModFileCandidateLocator;
import net.neoforged.neoforgespi.locating.IncompatibleFileReporting;
import net.neoforged.neoforgespi.locating.ModFileDiscoveryAttributes;

import java.io.IOException;
import java.net.URISyntaxException;
import java.nio.file.Path;

/**
 * Registers this distribution's embedded ordinary client module through FML's
 * public discovery SPI. The bootstrap and game code occupy disjoint packages.
 * The embedded archive stays inside the one installed file: nothing is extracted,
 * downloaded, written to the mods directory, or added to another profile.
 */
public final class MenuWorksLocator implements IModFileCandidateLocator {
    private static final String GAME_RESOURCE = "/META-INF/themenuworks/game.jar";
    private static final System.Logger LOG = System.getLogger(MenuWorksLocator.class.getName());

    @Override
    public void findCandidates(ILaunchContext context, IDiscoveryPipeline pipeline) {
        var resource = MenuWorksLocator.class.getResource(GAME_RESOURCE);
        if (resource == null) {
            throw new IllegalStateException("The Menu Works distribution is missing its embedded client module");
        }
        final Path embedded;
        try {
            embedded = Path.of(resource.toURI());
        } catch (URISyntaxException exception) {
            throw new IllegalStateException("The Menu Works embedded client module has an invalid resource URI", exception);
        }

        // On success FML owns these contents for the GAME module's lifetime.
        // addJarContent accepts this nested resource directly, without changing
        // the outer archive's already-discovered SERVICE-layer entry.
        JarContents contents = JarContents.of(embedded);
        try {
            pipeline.addJarContent(contents, ModFileDiscoveryAttributes.DEFAULT, IncompatibleFileReporting.ERROR)
                    .orElseThrow(() -> new IllegalStateException("FML did not accept the Menu Works embedded client module"));
        } catch (RuntimeException exception) {
            try { contents.close(); }
            catch (IOException closeFailure) { exception.addSuppressed(closeFailure); }
            throw exception;
        }
        LOG.log(System.Logger.Level.INFO, "The Menu Works registered its embedded themenuworks client module");
    }

    /**
     * Physical archive location for bounded origin diagnostics, or {@code null}
     * when unavailable. This uses loaded module metadata and performs no file I/O.
     * It is callable before FML constructs this locator.
     */
    public static Path originPath() {
        Module ownModule = MenuWorksLocator.class.getModule();
        ModuleLayer ownLayer = ownModule.getLayer();
        if (ownLayer == null || ownModule.getName() == null) return null;
        try {
            var module = ownLayer.configuration().findModule(ownModule.getName());
            if (module.isEmpty()) return null;
            var location = module.get().reference().location();
            if (location.isEmpty()) return null;
            Path path = Path.of(location.get());
            for (int depth = 0; depth < 8; depth++) {
                if (!(path.getFileSystem() instanceof UnionFileSystem union)) {
                    return path.toAbsolutePath().normalize();
                }
                Path parent = union.getPrimaryPath();
                if (parent.equals(path)) return null;
                path = parent;
            }
        } catch (RuntimeException ignored) {
            // Origin diagnostics must not prevent normal mod discovery or rendering.
        }
        return null;
    }
}
