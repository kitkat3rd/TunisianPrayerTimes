package com.tunisianprayertimes.buildlogic;

import com.android.build.api.variant.AndroidComponentsExtension;
import com.android.build.api.variant.SourceDirectories;
import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.tasks.TaskProvider;

/**
 * Bundles {@code sectors.json} ({@link GenerateSectorList}) as an asset of the TV app and the mosque admin app,
 * built from the phone app's place files so all three offer the same places.
 */
public class SectorListPlugin implements Plugin<Project> {

    @Override
    public void apply(Project project) {
        project.getPluginManager().withPlugin("com.android.application", applied -> {
            TaskProvider<GenerateSectorList> task = project.getTasks().register("generateSectorList", GenerateSectorList.class, it -> {
                var places = project.getRootProject().getLayout().getProjectDirectory().dir("../android-app/app/src/main/assets");
                it.getNeighborhoods().set(places.file("neighborhoods.json"));
                it.getDisplayNames().set(places.file("locality-display-names.json"));
                it.getOutputDirectory().set(project.getLayout().getBuildDirectory().dir("generated/sectorListAssets"));
            });
            AndroidComponentsExtension<?, ?, ?> components = project.getExtensions().getByType(AndroidComponentsExtension.class);
            components.onVariants(components.selector().all(), variant -> {
                SourceDirectories.Layered assets = variant.getSources().getAssets();
                if (assets != null) assets.addGeneratedSourceDirectory(task, GenerateSectorList::getOutputDirectory);
            });
        });
    }
}
