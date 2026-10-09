package com.xessmod;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import net.fabricmc.loader.api.FabricLoader;

public class XeSSNativesExtractor {
    public static void extractAndLoad() {
        try {
            Path nativesDir = FabricLoader.getInstance().getGameDir().resolve("mods").resolve("xess_natives");
            if (!Files.exists(nativesDir)) {
                Files.createDirectories(nativesDir);
            }
            
            String[] dlls = {"libxess.dll"}; // we might need libxess_vk.dll? No, the sdk only has libxess.dll
            
            for (String dll : dlls) {
                Path outPath = nativesDir.resolve(dll);
                if (!Files.exists(outPath)) {
                    InputStream in = XeSSNativesExtractor.class.getResourceAsStream("/assets/xessmod/" + dll);
                    if (in != null) {
                        Files.copy(in, outPath, StandardCopyOption.REPLACE_EXISTING);
                        in.close();
                    } else {
                        System.out.println("Warning: could not find " + dll + " in jar!");
                    }
                }
                // Try to load
                System.load(outPath.toAbsolutePath().toString());
                System.out.println("Loaded " + dll + " successfully.");
            }
        } catch (Exception e) {
            e.printStackTrace();
        }
    }
}
