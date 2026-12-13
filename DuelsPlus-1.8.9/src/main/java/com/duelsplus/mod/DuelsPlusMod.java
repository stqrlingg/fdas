package com.duelsplus.mod;

import net.minecraft.client.Minecraft;
import net.minecraft.client.network.NetworkPlayerInfo;
import net.minecraft.client.gui.FontRenderer;
import net.minecraft.client.gui.Gui;
import net.minecraft.command.CommandBase;
import net.minecraft.command.CommandException;
import net.minecraft.command.ICommandSender;
import net.minecraft.util.ChatComponentText;
import net.minecraft.util.EnumChatFormatting;
import net.minecraftforge.client.ClientCommandHandler;
import net.minecraftforge.client.event.ClientChatReceivedEvent;
import net.minecraftforge.client.event.RenderGameOverlayEvent;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLInitializationEvent;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;

import java.util.UUID;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * DuelsPlus 1.8.9 (API-Free Edition) - A lightweight Hypixel Duels utility and HUD mod.
 * No Hypixel API key or external profile request required. Nick detection uses the
 * UUID version supplied in the server player-list entry.
 */
@Mod(modid = DuelsPlusMod.MODID, name = DuelsPlusMod.NAME, version = DuelsPlusMod.VERSION, clientSideOnly = true)
public class DuelsPlusMod {

    public static final String MODID = "duelsplus";
    public static final String NAME = "DuelsPlus 1.8.9";
    public static final String VERSION = "1.2.0";

    // Mod Configuration & State
    private static boolean hudEnabled = true;
    private static int hudX = 10;
    private static int hudY = 10;

    // Session & Opponent Tracking
    private static String currentOpponent = "None";
    private static String opponentStatus = "Waiting for match...";
    private static String pendingOpponentCheck = null;
    private static int opponentCheckTicksRemaining = 0;
    private static int sessionWins = 0;
    private static int sessionLosses = 0;
    private static int sessionStreak = 0;

    // Regex patterns for Hypixel Duels chat messages
    private static final Pattern OPPONENT_PATTERN = Pattern.compile("^Opponent: (?:\\[.*?\\] )?([a-zA-Z0-9_]{1,16})$");
    private static final Pattern GAME_END_PATTERN = Pattern.compile("^\\s*(?:Winner|Winners|1st Killer) - (?:\\[.*?\\] )?([a-zA-Z0-9_]{1,16}).*$");

    @Mod.EventHandler
    public void init(FMLInitializationEvent event) {
        MinecraftForge.EVENT_BUS.register(this);
        ClientCommandHandler.instance.registerCommand(new DuelsPlusCommand());
    }

    /**
     * Listens to incoming chat messages to detect match start, opponent names, and match results.
     */
    @SubscribeEvent
    public void onChatReceived(ClientChatReceivedEvent event) {
        if (event.type != 0) return;

        String cleanMessage = EnumChatFormatting.getTextWithoutFormattingCodes(event.message.getUnformattedText()).trim();

        // 1. Check for Opponent Announcement at the start of a Duel
        Matcher opponentMatcher = OPPONENT_PATTERN.matcher(cleanMessage);
        if (opponentMatcher.matches()) {
            currentOpponent = opponentMatcher.group(1);
            opponentStatus = EnumChatFormatting.YELLOW + "Checking UUID...";
            pendingOpponentCheck = currentOpponent;
            opponentCheckTicksRemaining = 100; // Wait up to 5 seconds for the player-list entry.
            return;
        }

        // 2. Check for Game Over to update session stats
        Matcher endMatcher = GAME_END_PATTERN.matcher(cleanMessage);
        if (endMatcher.matches() && Minecraft.getMinecraft().thePlayer != null) {
            String winnerName = endMatcher.group(1);
            String myName = Minecraft.getMinecraft().thePlayer.getName();

            if (winnerName.equalsIgnoreCase(myName)) {
                sessionWins++;
                sessionStreak++;
            } else if (!currentOpponent.equals("None")) {
                sessionLosses++;
                sessionStreak = 0;
            }
        }
    }

    /**
     * Renders the HUD overlay showing current opponent, nick status, and local session stats.
     */
    @SubscribeEvent
    public void onRenderOverlay(RenderGameOverlayEvent.Post event) {
        if (event.type != RenderGameOverlayEvent.ElementType.ALL || !hudEnabled) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.thePlayer == null || mc.gameSettings.showDebugInfo) {
            return;
        }

        FontRenderer fr = mc.fontRendererObj;

        int boxWidth = 165;
        int boxHeight = 62;
        
        // Semi-transparent dark background & accent border
        Gui.drawRect(hudX, hudY, hudX + boxWidth, hudY + boxHeight, 0x90000000);
        Gui.drawRect(hudX, hudY, hudX + boxWidth, hudY + 2, 0xFF55FFFF);

        // Header
        fr.drawStringWithShadow(EnumChatFormatting.AQUA + "" + EnumChatFormatting.BOLD + "DUELS+", hudX + 5, hudY + 5, 0xFFFFFF);

        // Opponent Info
        int yOffset = hudY + 17;
        fr.drawStringWithShadow(EnumChatFormatting.WHITE + "Opponent: " + EnumChatFormatting.YELLOW + currentOpponent, hudX + 5, yOffset, 0xFFFFFF);
        yOffset += 11;
        fr.drawStringWithShadow(EnumChatFormatting.WHITE + "Status: " + opponentStatus, hudX + 5, yOffset, 0xFFFFFF);
        
        // Local Session Stats
        yOffset += 11;
        fr.drawStringWithShadow(EnumChatFormatting.WHITE + "Session: " + EnumChatFormatting.GREEN + sessionWins + "W" + 
                                  EnumChatFormatting.GRAY + " / " + EnumChatFormatting.RED + sessionLosses + "L", hudX + 5, yOffset, 0xFFFFFF);
        yOffset += 11;
        fr.drawStringWithShadow(EnumChatFormatting.WHITE + "Streak: " + EnumChatFormatting.GOLD + sessionStreak, hudX + 5, yOffset, 0xFFFFFF);
    }

    /**
     * Checks the UUID that Hypixel sends in the player-list packet.
     * Hypixel live nick UUIDs use UUID version 1; ordinary authenticated
     * Minecraft accounts use version 4. Other versions are left unknown so
     * NPCs or unusual entries are not incorrectly labelled as nicks.
     */
    @SubscribeEvent
    public void onClientTick(TickEvent.ClientTickEvent event) {
        if (event.phase != TickEvent.Phase.END || pendingOpponentCheck == null) {
            return;
        }

        Minecraft mc = Minecraft.getMinecraft();
        if (mc.theWorld == null || mc.getNetHandler() == null) {
            return;
        }

        for (NetworkPlayerInfo playerInfo : mc.getNetHandler().getPlayerInfoMap()) {
            if (playerInfo.getGameProfile() == null
                    || !pendingOpponentCheck.equalsIgnoreCase(playerInfo.getGameProfile().getName())) {
                continue;
            }

            UUID uuid = playerInfo.getGameProfile().getId();
            if (uuid == null) {
                continue;
            }

            int version = uuid.version();
            String checkedName = pendingOpponentCheck;
            pendingOpponentCheck = null;
            opponentCheckTicksRemaining = 0;

            if (version == 1) {
                opponentStatus = EnumChatFormatting.RED + "NICKED! (UUID v1)";
                sendClientMessage(EnumChatFormatting.AQUA + "[Duels+] " + EnumChatFormatting.RED
                        + "Warning: " + checkedName + " has a nick-style UUID (version 1).");
            } else if (version == 4) {
                opponentStatus = EnumChatFormatting.GREEN + "Normal UUID (v4)";
            } else {
                opponentStatus = EnumChatFormatting.GRAY + "Unknown UUID (v" + version + ")";
            }
            return;
        }

        opponentCheckTicksRemaining--;
        if (opponentCheckTicksRemaining <= 0) {
            pendingOpponentCheck = null;
            opponentStatus = EnumChatFormatting.GRAY + "UUID unavailable";
        }
    }

    /**
     * Safely sends a client-side chat message to the player.
     */
    private void sendClientMessage(final String msg) {
        Minecraft.getMinecraft().addScheduledTask(new Runnable() {
            @Override
            public void run() {
                if (Minecraft.getMinecraft().thePlayer != null) {
                    Minecraft.getMinecraft().thePlayer.addChatMessage(new ChatComponentText(msg));
                }
            }
        });
    }

    /**
     * Client-side command (/duelsplus or /dp) to configure the mod in-game.
     */
    public class DuelsPlusCommand extends CommandBase {

        @Override
        public String getCommandName() {
            return "duelsplus";
        }

        @Override
        public java.util.List<String> getCommandAliases() {
            return java.util.Arrays.asList("dp");
        }

        @Override
        public String getCommandUsage(ICommandSender sender) {
            return "/dp <hud|reset|pos> [args]";
        }

        @Override
        public int getRequiredPermissionLevel() {
            return 0;
        }

        @Override
        public void processCommand(ICommandSender sender, String[] args) throws CommandException {
            if (args.length == 0) {
                sendClientMessage(EnumChatFormatting.AQUA + "--- DuelsPlus 1.8.9 Help ---");
                sendClientMessage(EnumChatFormatting.YELLOW + "/dp hud" + EnumChatFormatting.GRAY + " - Toggle HUD overlay");
                sendClientMessage(EnumChatFormatting.YELLOW + "/dp reset" + EnumChatFormatting.GRAY + " - Reset session wins/losses");
                sendClientMessage(EnumChatFormatting.YELLOW + "/dp pos <x> <y>" + EnumChatFormatting.GRAY + " - Move HUD position");
                return;
            }

            String sub = args[0].toLowerCase();

            switch (sub) {
                case "hud":
                    hudEnabled = !hudEnabled;
                    sendClientMessage(EnumChatFormatting.AQUA + "[Duels+] HUD Overlay: " + (hudEnabled ? EnumChatFormatting.GREEN + "ON" : EnumChatFormatting.RED + "OFF"));
                    break;

                case "reset":
                    sessionWins = 0;
                    sessionLosses = 0;
                    sessionStreak = 0;
                    sendClientMessage(EnumChatFormatting.GREEN + "[Duels+] Session stats reset!");
                    break;

                case "pos":
                    if (args.length < 3) {
                        sendClientMessage(EnumChatFormatting.RED + "Usage: /dp pos <x> <y>");
                        return;
                    }
                    try {
                        hudX = Integer.parseInt(args[1]);
                        hudY = Integer.parseInt(args[2]);
                        sendClientMessage(EnumChatFormatting.GREEN + "[Duels+] HUD moved to (" + hudX + ", " + hudY + ")");
                    } catch (NumberFormatException e) {
                        sendClientMessage(EnumChatFormatting.RED + "Invalid coordinates! Please enter numbers.");
                    }
                    break;

                default:
                    sendClientMessage(EnumChatFormatting.RED + "Unknown subcommand. Type /dp for help.");
                    break;
            }
        }
    }
}
