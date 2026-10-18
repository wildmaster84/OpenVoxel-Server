/**
 * OpenVoxel plugin API — write server plugins the Bukkit way.
 *
 * <h2>Getting started</h2>
 * <ol>
 * <li>Create a class extending {@link net.openvoxel.server.plugin.Plugin}.</li>
 * <li>Add a {@code plugin.properties} to your jar root:
 * <pre>
 * name=MyPlugin
 * main=com.example.MyPlugin</pre></li>
 * <li>Drop the jar into the server's {@code plugins/} directory and
 * restart.</li>
 * </ol>
 *
 * <h2>A complete plugin</h2>
 * <pre>{@code
 * package com.example;
 *
 * import net.openvoxel.server.plugin.*;
 * import net.openvoxel.server.plugin.event.*;
 * import net.openvoxel.server.plugin.event.player.*;
 *
 * public class MyPlugin extends Plugin implements Listener {
 *     @Override public void onEnable() {
 *         // Events: annotate any method taking one event with @EventHandler
 *         VoxelServer.getPluginManager().registerEvents(this, this);
 *
 *         // Commands: chat lines starting with "/hello" route here
 *         VoxelServer.getCommandManager().register("hello", "Say hi",
 *                 (sender, args) -> sender.sendMessage("Hello, "
 *                         + sender.getName() + "!"), this);
 *
 *         // Scheduler: run on the server thread, 20 ticks = 1 second
 *         VoxelServer.getScheduler().runTimer(this,
 *                 () -> VoxelServer.broadcast("Still alive!"), 200, 1200);
 *     }
 *
 *     @EventHandler
 *     public void onJoin(PlayerJoinEvent e) {
 *         e.getPlayer().sendMessage("Welcome to the server!");
 *     }
 *
 *     @EventHandler(ignoreCancelled = true)
 *     public void onBreak(BlockBreakEvent e) {
 *         if (e.getY() < 10) e.setCancelled(true); // bedrock protection
 *     }
 * }
 * }</pre>
 *
 * <h2>The moving parts</h2>
 * <ul>
 * <li>{@link net.openvoxel.server.plugin.VoxelServer} — static entry point
 * for everything (players, world, entities, chat, riding, scheduling).
 * Safe from any context, including plugin constructors.</li>
 * <li>{@link net.openvoxel.server.plugin.Player} — a connected player:
 * messages, teleport, health, riding/sitting.</li>
 * <li>Events under {@code net.openvoxel.server.plugin.event.*} — implement
 * {@code Listener}, annotate handlers with {@code @EventHandler}. Events
 * implementing {@code Cancellable} can be vetoed with
 * {@code setCancelled(true)}.</li>
 * <li>{@link net.openvoxel.server.plugin.Scheduler} — delayed/repeating
 * tasks on the server sim thread (safe for world access).</li>
 * </ul>
 *
 * <h2>Threading rules</h2>
 * <p>Command executors and player/block/chat events run on connection
 * threads; chunk/liquid events run on sim threads; scheduler tasks run on
 * the sim thread. Keep handlers fast, mutate shared state carefully, and
 * hop onto the {@link net.openvoxel.server.plugin.Scheduler} for world
 * edits from other threads.
 */
package net.openvoxel.server.plugin;
