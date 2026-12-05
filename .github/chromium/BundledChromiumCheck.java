import me.friwi.jcefmaven.CefAppBuilder;
import me.friwi.jcefmaven.EnumProgress;

import java.io.File;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * The Browser HUD's Chromium comes with the mod on 64-bit Windows: jcefmaven, as MCEF runs it, installs Chromium from
 * the archive inside the built mod's jar (on the class path here) and downloads nothing; its mirror is pointed
 * nowhere, so a download would fail. Prints the steps it went through ("CHROMIUM") and fails if it downloaded or did
 * not install.
 */
public final class BundledChromiumCheck {
	public static void main(String[] args) throws Exception {
		File dir = new File("chromium-install");
		Set<EnumProgress> steps = EnumSet.noneOf(EnumProgress.class);
		CefAppBuilder builder = new CefAppBuilder();
		builder.setInstallDir(dir);
		builder.setMirrors(List.of("https://127.0.0.1:9/{mvn_version}/{platform}"));
		builder.setProgressHandler((step, percent) -> {
			if (steps.add(step)) System.out.println("CHROMIUM " + step);
		});
		long start = System.nanoTime();
		builder.install();
		boolean dll = new File(dir, "libcef.dll").isFile();
		System.out.printf("CHROMIUM installed in %.1f s: libcef.dll %s, steps %s%n", (System.nanoTime() - start) / 1e9, dll, steps);
		if (!dll || steps.contains(EnumProgress.DOWNLOADING)) System.exit(1);
	}
}
