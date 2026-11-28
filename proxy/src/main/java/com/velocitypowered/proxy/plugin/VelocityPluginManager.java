/*
 * Copyright (C) 2018-2023 Velocity Contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <https://www.gnu.org/licenses/>.
 */

package com.velocitypowered.proxy.plugin;

import static com.google.common.base.Preconditions.checkArgument;
import static com.google.common.base.Preconditions.checkNotNull;

import com.google.common.base.Joiner;
import com.google.inject.AbstractModule;
import com.google.inject.Module;
import com.google.inject.name.Names;
import com.velocitypowered.api.command.CommandManager;
import com.velocitypowered.api.event.EventManager;
import com.velocitypowered.api.plugin.InvalidPluginException;
import com.velocitypowered.api.plugin.PluginContainer;
import com.velocitypowered.api.plugin.PluginDescription;
import com.velocitypowered.api.plugin.PluginManager;
import com.velocitypowered.api.plugin.meta.PluginDependency;
import com.velocitypowered.api.proxy.ProxyServer;
import com.velocitypowered.proxy.VelocityServer;
import com.velocitypowered.proxy.plugin.loader.VelocityPluginContainer;
import com.velocitypowered.proxy.plugin.loader.java.JavaPluginLoader;
import com.velocitypowered.proxy.plugin.util.PluginDependencyUtils;
import edu.umd.cs.findbugs.annotations.Nullable;
import edu.umd.cs.findbugs.annotations.SuppressFBWarnings;
import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/**
 * Handles loading plugins and provides a registry for loaded plugins.
 */
public class VelocityPluginManager implements PluginManager {

  private static final Logger logger = LogManager.getLogger(VelocityPluginManager.class);

  private final Map<String, PluginContainer> pluginsById = new LinkedHashMap<>();
  private final Map<Object, PluginContainer> pluginInstances = new IdentityHashMap<>();
  private final Set<PluginContainer> plugins = new LinkedHashSet<>();
  private final VelocityServer server;

  public VelocityPluginManager(VelocityServer server) {
    this.server = checkNotNull(server, "server");
  }

  /**
   * Registers a plugin with the plugin manager.
   *
   * @param plugin the plugin to register
   */
  public void registerPlugin(PluginContainer plugin) {
    plugins.add(plugin);
    pluginsById.put(plugin.getDescription().getId(), plugin);
    plugin.getDescription().getProvidedIds().forEach(id -> pluginsById.put(id, plugin));
    Optional<?> instance = plugin.getInstance();
    instance.ifPresent(o -> pluginInstances.put(o, plugin));
  }

  /**
   * Loads all plugins from the specified {@code directory}.
   *
   * @param pluginDirectory the directory to load from
   * @param updateDirectory the directory to pull updated plugin files from
   * @throws IOException if we could not open the directory
   */
  @SuppressFBWarnings(value = "RCN_REDUNDANT_NULLCHECK_WOULD_HAVE_BEEN_A_NPE",
      justification = "I looked carefully and there's no way SpotBugs is right.")
  public void loadPlugins(Path pluginDirectory, @Nullable Path updateDirectory) throws IOException {
    checkNotNull(pluginDirectory, "directory");
    checkArgument(Files.isDirectory(pluginDirectory), "provided path isn't a directory");
    if (updateDirectory != null) {
      checkArgument(Files.isDirectory(updateDirectory), "provided path isn't a directory");
    }

    Map<String, PluginDescription> foundCandidates = new LinkedHashMap<>();
    JavaPluginLoader loader = new JavaPluginLoader(server, pluginDirectory);

    try (DirectoryStream<Path> stream = Files.newDirectoryStream(pluginDirectory,
        p -> Files.isRegularFile(p) && p.toString().endsWith(".jar"))) {
      for (Path path : stream) {
        try {
          PluginDescription candidate = loader.loadCandidate(path);

          // A plugin claims its own ID plus every ID it provides. If any of those are already
          // claimed by another candidate, don't load this one.
          List<String> claimedIds = new ArrayList<>(candidate.getProvidedIds().size() + 1);
          claimedIds.add(candidate.getId());
          claimedIds.addAll(candidate.getProvidedIds());

          PluginDescription conflict = null;
          String conflictingId = null;
          for (String id : claimedIds) {
            PluginDescription existing = foundCandidates.get(id);
            if (existing != null) {
              conflict = existing;
              conflictingId = id;
              break;
            }
          }

          if (conflict != null) {
            logger.error("Refusing to load plugin at path {} since ID {} was already "
                    + "claimed by a plugin loaded from {}",
                candidate.getSource().map(Objects::toString).orElse("<UNKNOWN>"),
                conflictingId,
                conflict.getSource().map(Objects::toString).orElse("<UNKNOWN>"));
            continue;
          }

          for (String id : claimedIds) {
            foundCandidates.put(id, candidate);
          }
        } catch (InvalidPluginException ex) {
          logger.error("Unable to load plugin {}: {}", path, ex.getMessage());
        } catch (Throwable e) {
          logger.error("Unable to load plugin {}", path, e);
        }
      }
    }

    // Update plugins if an update folder is defined
    if (updateDirectory != null) {
      updatePlugins(pluginDirectory, updateDirectory, foundCandidates, loader);
    }

    if (foundCandidates.isEmpty()) {
      // No plugins found
      return;
    }

    // foundCandidates indexes each candidate under its ID and any provided IDs, so dedupe before
    // sorting to avoid loading a plugin more than once.
    List<PluginDescription> sortedPlugins = PluginDependencyUtils.sortCandidates(
        new ArrayList<>(new LinkedHashSet<>(foundCandidates.values())));

    Map<String, PluginDescription> loadedCandidates = new HashMap<>();
    Map<PluginContainer, Module> pluginContainers = new LinkedHashMap<>();
    // Now load the plugins
    pluginLoad:
    for (PluginDescription candidate : sortedPlugins) {
      // Verify dependencies
      for (PluginDependency dependency : candidate.getDependencies()) {
        if (!dependency.isOptional() && !loadedCandidates.containsKey(dependency.getId())) {
          logger.error("Can't load plugin {} due to missing dependency {}", candidate.getId(),
              dependency.getId());
          continue pluginLoad;
        }
      }

      try {
        PluginDescription realPlugin = loader.createPluginFromCandidate(candidate);
        VelocityPluginContainer container = new VelocityPluginContainer(realPlugin);
        pluginContainers.put(container, loader.createModule(container));
        loadedCandidates.put(realPlugin.getId(), realPlugin);
        realPlugin.getProvidedIds().forEach(id -> loadedCandidates.putIfAbsent(id, realPlugin));
      } catch (Throwable e) {
        logger.error("Can't create module for plugin {}", candidate.getId(), e);
      }
    }

    // Make a global Guice module that with common bindings for every plugin
    AbstractModule commonModule = new AbstractModule() {
      @Override
      protected void configure() {
        bind(ProxyServer.class).toInstance(server);
        bind(PluginManager.class).toInstance(server.getPluginManager());
        bind(EventManager.class).toInstance(server.getEventManager());
        bind(CommandManager.class).toInstance(server.getCommandManager());
        for (PluginContainer container : pluginContainers.keySet()) {
          bind(PluginContainer.class)
              .annotatedWith(Names.named(container.getDescription().getId()))
              .toInstance(container);
        }
      }
    };

    for (Map.Entry<PluginContainer, Module> plugin : pluginContainers.entrySet()) {
      PluginContainer container = plugin.getKey();
      PluginDescription description = container.getDescription();

      try {
        loader.createPlugin(container, plugin.getValue(), commonModule);
      } catch (Throwable e) {
        logger.error("Can't create plugin {}", description.getId(), e);
        continue;
      }

      logger.info("Loaded plugin {} {} by {}", description.getId(), description.getVersion()
          .orElse("<UNKNOWN>"), Joiner.on(", ").join(description.getAuthors()));
      registerPlugin(container);
    }
  }

  private void updatePlugins(
      Path pluginDirectory,
      Path updateDirectory,
      Map<String, PluginDescription> found,
      JavaPluginLoader loader
  ) throws IOException {
    checkNotNull(updateDirectory, "updateDirectory");

    List<PluginDescription> availableUpdates = new ArrayList<>();
    JavaPluginLoader updateLoader = new JavaPluginLoader(server, updateDirectory);
    try (
        DirectoryStream<Path> stream = Files.newDirectoryStream(updateDirectory, path ->
            Files.isRegularFile(path) && path.toString().endsWith(".jar"))
    ) {
      for (Path path : stream) {
        try {
          availableUpdates.add(updateLoader.loadCandidate(path));
        } catch (Exception e) {
          logger.error("Unable to load plugin candidate {}", path, e);
        }
      }
    }

    for (PluginDescription availableUpdate : availableUpdates) {
      PluginDescription potentialMatch = found.get(availableUpdate.getId());

      // This should not happen but acts as a failsafe
      if (availableUpdate.getSource().isEmpty()) {
        logger.warn("No source for plugin {} found", availableUpdate.getId());
        continue;
      }

      if (potentialMatch != null) {
        if (potentialMatch.getSource().isEmpty()) {
          logger.warn("No source for plugin {} found, continuing without update.",
              potentialMatch.getId());
          continue;
        }

        // Remove outdated plugin file
        try {
          Files.deleteIfExists(potentialMatch.getSource().get());
        } catch (IOException e) {
          logger.error("Unable to delete plugin {} from plugins folder at {}",
              potentialMatch.getId(), pluginDirectory.toString(), e);
          continue;
        }
        // The old candidate is indexed under its ID and every ID it provides.
        found.values().removeIf(d -> d == potentialMatch);
      }

      Path newPath = pluginDirectory.resolve(availableUpdate.getSource().get().getFileName());
      try {
        Files.move(availableUpdate.getSource().get(), newPath);
        logger.info("Successfully updated plugin {} to version {}",
            availableUpdate.getId(), availableUpdate.getVersion());
        PluginDescription movedDescription = loader.loadCandidate(newPath);
        List<String> claimedIds = new ArrayList<>(movedDescription.getProvidedIds());
        claimedIds.add(0, movedDescription.getId());
        String conflictingId = claimedIds.stream().filter(found::containsKey).findFirst()
            .orElse(null);
        if (conflictingId != null) {
          logger.error("Refusing to load updated plugin {} since ID {} was already claimed by "
                  + "a plugin loaded from {}", newPath, conflictingId,
              found.get(conflictingId).getSource().map(Objects::toString).orElse("<UNKNOWN>"));
          continue;
        }
        for (String id : claimedIds) {
          found.put(id, movedDescription);
        }
      } catch (Exception e) {
        logger.error("Unable to update plugin {}", availableUpdate.getId(), e);
      }
    }
  }

  @Override
  public Optional<PluginContainer> fromInstance(Object instance) {
    checkNotNull(instance, "instance");

    if (instance instanceof PluginContainer) {
      return Optional.of((PluginContainer) instance);
    }

    return Optional.ofNullable(pluginInstances.get(instance));
  }

  @Override
  public Optional<PluginContainer> getPlugin(String id) {
    checkNotNull(id, "id");
    return Optional.ofNullable(pluginsById.get(id));
  }

  @Override
  public Collection<PluginContainer> getPlugins() {
    return Collections.unmodifiableCollection(plugins);
  }

  @Override
  public boolean isLoaded(String id) {
    return pluginsById.containsKey(id);
  }

  @Override
  public void addToClasspath(Object plugin, Path path) {
    checkNotNull(plugin, "instance");
    checkNotNull(path, "path");
    Optional<PluginContainer> optContainer = fromInstance(plugin);
    checkArgument(optContainer.isPresent(), "plugin is not loaded");
    Optional<?> optInstance = optContainer.get().getInstance();
    checkArgument(optInstance.isPresent(), "plugin has no instance");

    ClassLoader pluginClassloader = optInstance.get().getClass().getClassLoader();
    if (pluginClassloader instanceof PluginClassLoader) {
      ((PluginClassLoader) pluginClassloader).addPath(path);
    } else {
      throw new UnsupportedOperationException(
          "Operation is not supported on non-Java Velocity plugins.");
    }
  }
}
