package net.md_5.bungee.connection;

import com.google.common.base.Function;
import com.google.common.base.Preconditions;
import com.google.common.collect.Lists;
import com.google.common.io.ByteArrayDataOutput;
import com.google.common.io.ByteStreams;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.mojang.brigadier.context.StringRange;
import com.mojang.brigadier.suggestion.Suggestion;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.tree.CommandNode;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufAllocator;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import io.netty.channel.unix.DomainSocketAddress;
import java.io.DataInput;
import java.net.InetSocketAddress;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import net.md_5.bungee.ServerConnection;
import net.md_5.bungee.ServerConnection.KeepAliveData;
import net.md_5.bungee.ServerConnector;
import net.md_5.bungee.UserConnection;
import net.md_5.bungee.Util;
import net.md_5.bungee.api.Callback;
import net.md_5.bungee.api.ProxyServer;
import net.md_5.bungee.api.ResourcePackInfo;
import net.md_5.bungee.api.ServerLink;
import net.md_5.bungee.api.chat.BaseComponent;
import net.md_5.bungee.api.chat.TextComponent;
import net.md_5.bungee.api.config.ServerInfo;
import net.md_5.bungee.api.connection.ProxiedPlayer;
import net.md_5.bungee.api.connection.Server;
import net.md_5.bungee.api.event.PlayerConfigurationEvent;
import net.md_5.bungee.api.event.PluginMessageEvent;
import net.md_5.bungee.api.event.ServerConnectEvent;
import net.md_5.bungee.api.event.ServerDisconnectEvent;
import net.md_5.bungee.api.event.ServerKickEvent;
import net.md_5.bungee.api.event.ServerResourcePackRemoveEvent;
import net.md_5.bungee.api.event.ServerResourcePackSendEvent;
import net.md_5.bungee.api.event.ServerSendServerLinksEvent;
import net.md_5.bungee.api.event.TabCompleteResponseEvent;
import net.md_5.bungee.api.plugin.Command;
import net.md_5.bungee.api.plugin.TabExecutor;
import net.md_5.bungee.api.score.Objective;
import net.md_5.bungee.api.score.Position;
import net.md_5.bungee.api.score.Score;
import net.md_5.bungee.api.score.Scoreboard;
import net.md_5.bungee.api.score.Team;
import net.md_5.bungee.entitymap.EntityMap;
import net.md_5.bungee.netty.ChannelWrapper;
import net.md_5.bungee.netty.PacketHandler;
import net.md_5.bungee.protocol.DefinedPacket;
import net.md_5.bungee.protocol.PacketWrapper;
import net.md_5.bungee.protocol.Protocol;
import net.md_5.bungee.protocol.ProtocolConstants;
import net.md_5.bungee.protocol.packet.BossBar;
import net.md_5.bungee.protocol.packet.BundleDelimiter;
import net.md_5.bungee.protocol.packet.Commands;
import net.md_5.bungee.protocol.packet.FinishConfiguration;
import net.md_5.bungee.protocol.packet.KeepAlive;
import net.md_5.bungee.protocol.packet.Kick;
import net.md_5.bungee.protocol.packet.KnownPacks;
import net.md_5.bungee.protocol.packet.Login;
import net.md_5.bungee.protocol.packet.PlayerListItem;
import net.md_5.bungee.protocol.packet.PlayerListItemRemove;
import net.md_5.bungee.protocol.packet.PlayerListItemUpdate;
import net.md_5.bungee.protocol.packet.PluginMessage;
import net.md_5.bungee.protocol.packet.ResourcePackRemove;
import net.md_5.bungee.protocol.packet.ResourcePackRequest;
import net.md_5.bungee.protocol.packet.ResourcePackResponse;
import net.md_5.bungee.protocol.packet.Respawn;
import net.md_5.bungee.protocol.packet.ScoreboardDisplay;
import net.md_5.bungee.protocol.packet.ScoreboardObjective;
import net.md_5.bungee.protocol.packet.ScoreboardScore;
import net.md_5.bungee.protocol.packet.ScoreboardScoreReset;
import net.md_5.bungee.protocol.packet.ServerData;
import net.md_5.bungee.protocol.packet.ServerLinks;
import net.md_5.bungee.protocol.packet.SetCompression;
import net.md_5.bungee.protocol.packet.TabCompleteResponse;
import net.md_5.bungee.tab.TabList;

@RequiredArgsConstructor
public class DownstreamBridge extends PacketHandler
{

    private static final Pattern PLAUSIBLE_SHA1_HASH = Pattern.compile( "^[a-z0-9]{40}$" );
    // #3246: Recent versions of MinecraftForge alter Vanilla behaviour and require a command so that the executable flag is set
    // If the flag is not set, then the command will appear and successfully tab complete, but cannot be successfully executed
    private static final com.mojang.brigadier.Command DUMMY_COMMAND = (context) ->
    {
        return 0;
    };
    //
    private final ProxyServer bungee;
    private final UserConnection con;
    private final ServerConnection server;
    private boolean receivedLogin;

    @Override
    public void exception(Throwable t) throws Exception
    {
        if ( server.isObsolete() )
        {
            // do not perform any actions if the user has already moved
            return;
        }

        ServerInfo def = con.updateAndGetNextServer( server.getInfo() );
        if ( def != null )
        {
            server.setObsolete( true );
            con.connectNow( def, ServerConnectEvent.Reason.SERVER_DOWN_REDIRECT );
            con.sendMessage( bungee.getTranslation( "server_went_down", def.getName() ) );
        } else
        {
            con.disconnect( Util.exception( t ) );
        }
    }

    @Override
    public void disconnected(ChannelWrapper channel) throws Exception
    {
        // We lost connection to the server
        server.getInfo().removePlayer( con );
        if ( bungee.getReconnectHandler() != null )
        {
            bungee.getReconnectHandler().setServer( con );
        }

        ServerDisconnectEvent serverDisconnectEvent = new ServerDisconnectEvent( con, server.getInfo() );
        bungee.getPluginManager().callEvent( serverDisconnectEvent );

        if ( server.isObsolete() )
        {
            // do not perform any actions if the user has already moved
            return;
        }

        ServerInfo def = con.updateAndGetNextServer( server.getInfo() );
        if ( def != null )
        {
            server.setObsolete( true );
            con.connectNow( def, ServerConnectEvent.Reason.SERVER_DOWN_REDIRECT );
            con.sendMessage( bungee.getTranslation( "server_went_down", def.getName() ) );
        } else
        {
            con.disconnect( bungee.getTranslation( "lost_connection" ) );
        }
    }

    @Override
    public boolean shouldHandle(PacketWrapper packet) throws Exception
    {
        return !server.isObsolete();
    }

    @Override
    public void handle(PacketWrapper packet) throws Exception
    {
        EntityMap rewrite = con.getEntityRewrite();
        if ( rewrite != null && con.getCh().getEncodeProtocol() == Protocol.GAME )
        {
            rewrite.rewriteClientbound( packet.buf, con.getServerEntityId(), con.getClientEntityId(), con.getPendingConnection().getVersion() );
        }
        con.sendPacket( packet );
    }

    @Override
    public void handle(KeepAlive alive) throws Exception
    {
        int timeout = bungee.getConfig().getTimeout();
        if ( timeout <= 0 || server.getKeepAlives().size() < timeout / 50 ) // Some people disable timeout, otherwise allow a theoretical maximum of 1 keepalive per tick
        {
            server.getKeepAlives().add( new KeepAliveData( alive.getRandomId(), System.currentTimeMillis() ) );
        }
        // In 1.20.2 the server can enter game phase and send KeepAlive to the client while the client is still config phase,
        // resulting in clientside exceptions because of different packet ids.
        // To fix this, we don't forward the ByteBuf and just send the packet manually.
        // I think the reason for that is that in 1.20.2 the server does not wait for any responses of the client
        // in config phase, so it directly send finish config enters game and then waits for client and sends KeepAlive.
        con.unsafe().sendPacket( alive );
        throw CancelSendSignal.INSTANCE;
    }

    @Override
    public void handle(PlayerListItem playerList) throws Exception
    {
        con.getTabListHandler().onUpdate( TabList.rewrite( playerList ) );
        throw CancelSendSignal.INSTANCE; // Always throw because of profile rewriting
    }

    @Override
    public void handle(PlayerListItemRemove playerList) throws Exception
    {
        con.getTabListHandler().onUpdate( TabList.rewrite( playerList ) );
        throw CancelSendSignal.INSTANCE; // Always throw because of profile rewriting
    }

    @Override
    public void handle(PlayerListItemUpdate playerList) throws Exception
    {
        con.getTabListHandler().onUpdate( TabList.rewrite( playerList ) );
        throw CancelSendSignal.INSTANCE; // Always throw because of profile rewriting
    }

    @Override
    public void handle(ScoreboardObjective objective) throws Exception
    {
        Scoreboard serverScoreboard = con.getServerSentScoreboard();
        switch ( objective.getAction() )
        {
            case 0:
                serverScoreboard.addObjective( new Objective( objective.getName(), ( objective.getValue().isLeft() ) ? objective.getValue().getLeft() : con.getChatSerializer().toString( objective.getValue().getRight() ), objective.getType().toString() ) );
                break;
            case 1:
                serverScoreboard.removeObjective( objective.getName() );
                break;
            case 2:
                Objective oldObjective = serverScoreboard.getObjective( objective.getName() );
                if ( oldObjective != null )
                {
                    oldObjective.setValue( ( objective.getValue().isLeft() ) ? objective.getValue().getLeft() : con.getChatSerializer().toString( objective.getValue().getRight() ) );
                    oldObjective.setType( objective.getType().toString() );
                }
                break;
            default:
                throw new IllegalArgumentException( "Unknown objective action: " + objective.getAction() );
        }
    }

    @Override
    public void handle(ScoreboardScore score) throws Exception
    {
        Scoreboard serverScoreboard = con.getServerSentScoreboard();
        switch ( score.getAction() )
        {
            case 0:
                Score s = new Score( score.getItemName(), score.getScoreName(), score.getValue() );
                serverScoreboard.removeScore( score.getItemName() );
                serverScoreboard.addScore( s );
                break;
            case 1:
                serverScoreboard.removeScore( score.getItemName() );
                break;
            default:
                throw new IllegalArgumentException( "Unknown scoreboard action: " + score.getAction() );
        }
    }

    @Override
    public void handle(ScoreboardScoreReset scoreboardScoreReset) throws Exception
    {
        Scoreboard serverScoreboard = con.getServerSentScoreboard();

        // TODO: Expand score API to handle objective values. Shouldn't matter currently as only used for removing score entries.
        if ( scoreboardScoreReset.getScoreName() == null )
        {
            serverScoreboard.removeScore( scoreboardScoreReset.getItemName() );
        }
    }

    @Override
    public void handle(ScoreboardDisplay displayScoreboard) throws Exception
    {
        Scoreboard serverScoreboard = con.getServerSentScoreboard();
        serverScoreboard.setName( displayScoreboard.getName() );
        serverScoreboard.setPosition( Position.values()[displayScoreboard.getPosition()] );
    }

    @Override
    public void handle(net.md_5.bungee.protocol.packet.Team team) throws Exception
    {
        Scoreboard serverScoreboard = con.getServerSentScoreboard();
        // Remove team and move on
        if ( team.getMode() == 1 )
        {
            serverScoreboard.removeTeam( team.getName() );
            return;
        }

        // Create or get old team
        Team t;
        if ( team.getMode() == 0 )
        {
            t = new Team( team.getName() );
            serverScoreboard.addTeam( t );
        } else
        {
            t = serverScoreboard.getTeam( team.getName() );
        }

        if ( t != null )
        {
            if ( team.getMode() == 0 || team.getMode() == 2 )
            {
                t.setDisplayName( team.getDisplayName().getLeftOrCompute( (component) -> con.getChatSerializer().toString( component ) ) );
                t.setPrefix( team.getPrefix().getLeftOrCompute( (component) -> con.getChatSerializer().toString( component ) ) );
                t.setSuffix( team.getSuffix().getLeftOrCompute( (component) -> con.getChatSerializer().toString( component ) ) );
                t.setFriendlyFire( team.getFriendlyFire() );
                t.setNameTagVisibility( team.getNameTagVisibility().isLeft() ? team.getNameTagVisibility().getLeft() : team.getNameTagVisibility().getRight().getKey() );
                t.setColor( team.getColor().orElse( 0 ) );
                if ( team.getCollisionRule() != null )
                {
                    t.setCollisionRule( team.getCollisionRule().isLeft() ? team.getCollisionRule().getLeft() : team.getCollisionRule().getRight().getKey() );
                }
            }
            if ( team.getPlayers() != null )
            {
                for ( String s : team.getPlayers() )
                {
                    if ( team.getMode() == 0 || team.getMode() == 3 )
                    {
                        t.addPlayer( s );
                    } else if ( team.getMode() == 4 )
                    {
                        t.removePlayer( s );
                    }
                }
            }
        }
    }

    @Override
    @SuppressWarnings("checkstyle:avoidnestedblocks")
    public void handle(PluginMessage pluginMessage) throws Exception
    {
        DataInput in = pluginMessage.getStream();
        PluginMessageEvent event = new PluginMessageEvent( server, con, pluginMessage.getTag(), pluginMessage.getData().clone() );

        if ( bungee.getPluginManager().callEvent( event ).isCancelled() )
        {
            throw CancelSendSignal.INSTANCE;
        }

        if ( pluginMessage.getTag().equals( con.getPendingConnection().getVersion() >= ProtocolConstants.MINECRAFT_1_13 ? "minecraft:brand" : "MC|Brand" ) )
        {
            ByteBuf brand = Unpooled.wrappedBuffer( pluginMessage.getData() );
            String serverBrand = DefinedPacket.readString( brand );
            brand.release();

            Preconditions.checkState( !serverBrand.contains( bungee.getName() ), "Cannot connect proxy to itself!" );

            brand = ByteBufAllocator.DEFAULT.heapBuffer();
            DefinedPacket.writeString( bungee.getName() + " (" + bungee.getVersion() + ")" + " <- " + serverBrand, brand );
            pluginMessage.setData( DefinedPacket.toArray( brand ) );
            brand.release();
            // changes in the packet are ignored so we need to send it manually
            con.unsafe().sendPacket( pluginMessage );
            throw CancelSendSignal.INSTANCE;
        }

        if ( pluginMessage.getTag().equals( PluginMessage.BUNGEE_CHANNEL_LEGACY ) )
        {
            ByteArrayDataOutput out = ByteStreams.newDataOutput();
            String subChannel = in.readUTF();

            switch ( subChannel )
            {
                case "ForwardToPlayer":
                {
                    ProxiedPlayer target = bungee.getPlayer( in.readUTF() );
                    if ( target != null )
                    {
                        // Read data from server
                        String channel = in.readUTF();
                        short len = in.readShort();
                        byte[] data = new byte[ len ];
                        in.readFully( data );

                        // Prepare new data to send
                        out.writeUTF( channel );
                        out.writeShort( data.length );
                        out.write( data );
                        byte[] payload = out.toByteArray();

                        target.getServer().sendData( PluginMessage.BUNGEE_CHANNEL_LEGACY, payload );
                    }

                    // Null out stream, important as we don't want to send to ourselves
                    out = null;
                    break;
                }
                case "Forward":
                {
                    // Read data from server
                    String target = in.readUTF();
                    String channel = in.readUTF();
                    short len = in.readShort();
                    byte[] data = new byte[ len ];
                    in.readFully( data );

                    // Prepare new data to send
                    out.writeUTF( channel );
                    out.writeShort( data.length );
                    out.write( data );
                    byte[] payload = out.toByteArray();

                    // Null out stream, important as we don't want to send to ourselves
                    out = null;

                    switch ( target )
                    {
                        case "ALL":
                            for ( ServerInfo server : bungee.getServers().values() )
                            {
                                if ( server != this.server.getInfo() )
                                {
                                    server.sendData( PluginMessage.BUNGEE_CHANNEL_LEGACY, payload );
                                }
                            }
                            break;
                        case "ONLINE":
                            for ( ServerInfo server : bungee.getServers().values() )
                            {
                                if ( server != this.server.getInfo() )
                                {
                                    server.sendData( PluginMessage.BUNGEE_CHANNEL_LEGACY, payload, false );
                                }
                            }
                            break;
                        default:
                            ServerInfo server = bungee.getServerInfo( target );
                            if ( server != null )
                            {
                                server.sendData( PluginMessage.BUNGEE_CHANNEL_LEGACY, payload );
                            }
                            break;
                    }
                    break;
                }
                case "Connect":
                {
                    ServerInfo server = bungee.getServerInfo( in.readUTF() );
                    if ( server != null )
                    {
                        con.connect( server, ServerConnectEvent.Reason.PLUGIN_MESSAGE );
                    }
                    break;
                }
                case "ConnectOther":
                {
                    ProxiedPlayer player = bungee.getPlayer( in.readUTF() );
                    if ( player != null )
                    {
                        ServerInfo server = bungee.getServerInfo( in.readUTF() );
                        if ( server != null )
                        {
                            player.connect( server );
                        }
                    }
                    break;
                }
                case "GetPlayerServer":
                {
                    String name = in.readUTF();
                    ProxiedPlayer player = bungee.getPlayer( name );
                    out.writeUTF( "GetPlayerServer" );
                    out.writeUTF( name );
                    if ( player == null )
                    {
                        out.writeUTF( "" );
                        break;
                    }
                    Server srv = player.getServer();
                    if ( srv == null )
                    {
                        out.writeUTF( "" );
                    } else
                    {
                        out.writeUTF( srv.getInfo().getName() );
                    }
                    break;
                }
                case "IP":
                    out.writeUTF( "IP" );
                    if ( con.getSocketAddress() instanceof InetSocketAddress )
                    {
                        out.writeUTF( con.getAddress().getHostString() );
                        out.writeInt( con.getAddress().getPort() );
                    } else
                    {
                        out.writeUTF( "unix://" + ( (DomainSocketAddress) con.getSocketAddress() ).path() );
                        out.writeInt( 0 );
                    }
                    break;
                case "IPOther":
                {
                    ProxiedPlayer player = bungee.getPlayer( in.readUTF() );
                    if ( player != null )
                    {
                        out.writeUTF( "IPOther" );
                        out.writeUTF( player.getName() );
                        if ( player.getSocketAddress() instanceof InetSocketAddress )
                        {
                            InetSocketAddress address = (InetSocketAddress) player.getSocketAddress();
                            out.writeUTF( address.getHostString() );
                            out.writeInt( address.getPort() );
                        } else
                        {
                            out.writeUTF( "unix://" + ( (DomainSocketAddress) player.getSocketAddress() ).path() );
                            out.writeInt( 0 );
                        }
                    }
                    break;
                }
                case "PlayerCount":
                {
                    String target = in.readUTF();
                    out.writeUTF( "PlayerCount" );
                    if ( target.equals( "ALL" ) )
                    {
                        out.writeUTF( "ALL" );
                        out.writeInt( bungee.getOnlineCount() );
                    } else
                    {
                        ServerInfo server = bungee.getServerInfo( target );
                        if ( server != null )
                        {
                            out.writeUTF( server.getName() );
                            out.writeInt( server.getPlayers().size() );
                        }
                    }
                    break;
                }
                case "PlayerList":
                {
                    String target = in.readUTF();
                    out.writeUTF( "PlayerList" );
                    if ( target.equals( "ALL" ) )
                    {
                        out.writeUTF( "ALL" );
                        out.writeUTF( Util.csv( bungee.getPlayers() ) );
                    } else
                    {
                        ServerInfo server = bungee.getServerInfo( target );
                        if ( server != null )
                        {
                            out.writeUTF( server.getName() );
                            out.writeUTF( Util.csv( server.getPlayers() ) );
                        }
                    }
                    break;
                }
                case "GetServers":
                {
                    out.writeUTF( "GetServers" );
                    out.writeUTF( Util.csv( bungee.getServers().keySet() ) );
                    break;
                }
                case "Message":
                {
                    String target = in.readUTF();
                    String message = in.readUTF();
                    if ( target.equals( "ALL" ) )
                    {
                        for ( ProxiedPlayer player : bungee.getPlayers() )
                        {
                            player.sendMessage( message );
                        }
                    } else
                    {
                        ProxiedPlayer player = bungee.getPlayer( target );
                        if ( player != null )
                        {
                            player.sendMessage( message );
                        }
                    }
                    break;
                }
                case "MessageRaw":
                {
                    String target = in.readUTF();
                    BaseComponent[] message = con.getChatSerializer().parse( in.readUTF() );
                    if ( target.equals( "ALL" ) )
                    {
                        for ( ProxiedPlayer player : bungee.getPlayers() )
                        {
                            player.sendMessage( message );
                        }
                    } else
                    {
                        ProxiedPlayer player = bungee.getPlayer( target );
                        if ( player != null )
                        {
                            player.sendMessage( message );
                        }
                    }
                    break;
                }
                case "GetServer":
                {
                    out.writeUTF( "GetServer" );
                    out.writeUTF( server.getInfo().getName() );
                    break;
                }
                case "UUID":
                {
                    out.writeUTF( "UUID" );
                    out.writeUTF( con.getUUID() );
                    break;
                }
                case "UUIDOther":
                {
                    ProxiedPlayer player = bungee.getPlayer( in.readUTF() );
                    if ( player != null )
                    {
                        out.writeUTF( "UUIDOther" );
                        out.writeUTF( player.getName() );
                        out.writeUTF( player.getUUID() );
                    }
                    break;
                }
                case "ServerIP":
                {
                    ServerInfo info = bungee.getServerInfo( in.readUTF() );
                    if ( info != null && !info.getAddress().isUnresolved() )
                    {
                        out.writeUTF( "ServerIP" );
                        out.writeUTF( info.getName() );
                        out.writeUTF( info.getAddress().getAddress().getHostAddress() );
                        out.writeShort( info.getAddress().getPort() );
                    }
                    break;
                }
                case "KickPlayer":
                {
                    ProxiedPlayer player = bungee.getPlayer( in.readUTF() );
                    if ( player != null )
                    {
                        String kickReason = in.readUTF();
                        player.disconnect( new TextComponent( kickReason ) );
                    }
                    break;
                }
                case "KickPlayerRaw":
                {
                    ProxiedPlayer player = bungee.getPlayer( in.readUTF() );
                    if ( player != null )
                    {
                        BaseComponent[] kickReason = con.getChatSerializer().parse( in.readUTF() );
                        player.disconnect( kickReason );
                    }
                    break;
                }
            }

            // Check we haven't set out to null, and we have written data, if so reply back back along the BungeeCord channel
            if ( out != null )
            {
                byte[] b = out.toByteArray();
                if ( b.length != 0 )
                {
                    server.sendData( PluginMessage.BUNGEE_CHANNEL_LEGACY, b );
                }
            }

            throw CancelSendSignal.INSTANCE;
        }
    }

    @Override
    public void handle(Kick kick) throws Exception
    {
        ServerInfo def = con.updateAndGetNextServer( server.getInfo() );
        ServerKickEvent event = bungee.getPluginManager().callEvent( new ServerKickEvent( con, server.getInfo(), new BaseComponent[]
        {
            kick.getMessage()
        }, def, ServerKickEvent.State.CONNECTED ) );
        if ( event.isCancelled() && event.getCancelServer() != null )
        {
            con.connectNow( event.getCancelServer(), ServerConnectEvent.Reason.KICK_REDIRECT );
        } else
        {
            con.disconnect( event.getKickReasonComponent() ); // TODO: Prefix our own stuff.
        }
        server.setObsolete( true );
        throw CancelSendSignal.INSTANCE;
    }

    @Override
    public void handle(SetCompression setCompression) throws Exception
    {
        server.getCh().setCompressionThreshold( setCompression.getThreshold() );
    }

    @Override
    public void handle(ResourcePackRemove remove) throws Exception
    {
        ServerResourcePackRemoveEvent event = bungee.getPluginManager().callEvent( new ServerResourcePackRemoveEvent( con, server.getInfo(), remove.getId() ) );
        if ( event.isCancelled() )
        {
            throw CancelSendSignal.INSTANCE;
        }

        if ( remove.getId() != null )
        {
            con.getResourcePackHandler().removeResourcePack( remove.getId() );
        } else
        {
            con.getResourcePackHandler().clearAppliedPacks();
        }
    }

    @Override
    public void handle(ResourcePackRequest request) throws Exception
    {
        byte[] hash = null;
        if ( request.getHash() != null && !request.getHash().isEmpty() && PLAUSIBLE_SHA1_HASH.matcher( request.getHash() ).matches() )
        {
            hash = ByteBufUtil.decodeHexDump( request.getHash() );
        }
        ResourcePackInfo packInfo = new ResourcePackInfo( request.getId(), request.getUrl(),
            request.getPromptMessage(), request.isForced(), hash, ResourcePackInfo.Origin.DOWNSTREAM_SERVER, ResourcePackInfo.Origin.DOWNSTREAM_SERVER );

        ServerResourcePackSendEvent event = bungee.getPluginManager().callEvent( new ServerResourcePackSendEvent( packInfo, con, server.getInfo() ) );
        if ( event.isCancelled() )
        {
            // write declined
            server.unsafe().sendPacket( new ResourcePackResponse( request.getId(), request.getHash(), ResourcePackResponse.Result.DECLINED ) );
            throw CancelSendSignal.INSTANCE;
        }

        boolean packModded = false;
        if ( !packInfo.equals( event.getPackInfo() ) )
        {
            packInfo = new ResourcePackInfo( event.getPackInfo().getId(), event.getPackInfo().getUrl(),
                event.getPackInfo().getPrompt(), event.getPackInfo().isShouldForce(),
                event.getPackInfo().getHash(), ResourcePackInfo.Origin.PROXY_PLUGIN, ResourcePackInfo.Origin.DOWNSTREAM_SERVER );
            packModded = true;
        }

        if ( con.getResourcePackHandler().hasPackAppliedByHash( packInfo.getHash() ) )
        {
            // do not apply a pack that has already been applied
            server.unsafe().sendPacket( new ResourcePackResponse( request.getId(), request.getHash(), ResourcePackResponse.Result.ACCEPTED ) );
            if ( server.getCh().getEncodeVersion() >= ProtocolConstants.MINECRAFT_1_20_3 )
            {
                server.unsafe().sendPacket( new ResourcePackResponse( request.getId(), request.getHash(), ResourcePackResponse.Result.DOWNLOADED ) );
            }
            server.unsafe().sendPacket( new ResourcePackResponse( request.getId(), request.getHash(), ResourcePackResponse.Result.SUCCESSFUL ) );
            if ( packModded )
            {
                bungee.getLogger().warning( "A plugin has tried to modify a resource pack provided by the backend server with a resource pack already applied, the applying is skipped." );
            }
            throw CancelSendSignal.INSTANCE;
        } else
        {
            con.getResourcePackHandler().queueResourcePack( packInfo );
            // always throw at this point, our own queue will handle sending the request
            throw CancelSendSignal.INSTANCE;
        }
    }

    /* TODO
    @Override
    public void handle(ViewDistance viewDistance)
    {
        // Packet hierarchy shows that the server sends ViewDistance after the join message
        // that is the perfect time to send bungee's resource pack if the client doesn't have it already.

        // Firstly check if we have a specified resource pack in the config
        if ( bungee.getConfig().getResourcePack().isEmpty() )
        {
            // We don't have a resource pack set, return.
            return;
        }

        // Then check if the client already has a resource pack.
        if ( con.getResourcePackHash() != null || con.getRequestedResourcePackHash() != null )
        {
            // We probably don't want to override a resource pack se(n)t by someone else.
            return;
        }

        // Try to send our resource pack
        con.sendResourcePack( bungee.getConfig().getResourcePack(), bungee.getConfig().getResourcePackHash(), bungee.getConfig().isResourcePackForced(), bungee.getConfig().getResourcePackPromptMessage() );
    }
     */

    @Override
    public void handle(TabCompleteResponse tabCompleteResponse) throws Exception
    {
        List<String> commands = tabCompleteResponse.getCommands();
        if ( commands == null )
        {
            commands = Lists.transform( tabCompleteResponse.getSuggestions().getList(), new Function<Suggestion, String>()
            {
                @Override
                public String apply(Suggestion input)
                {
                    return input.getText();
                }
            } );
        } else
        {
            String last = con.getLastCommandTabbed();
            if ( last != null )
            {
                String commandName = last.toLowerCase( Locale.ROOT );
                commands.addAll( bungee.getPluginManager().getCommands().stream()
                        .filter( (entry) ->
                        {
                            String lowerCase = entry.getKey().toLowerCase( Locale.ROOT );
                            return lowerCase.startsWith( commandName ) && entry.getValue().hasPermission( con ) && !bungee.getDisabledCommands().contains( lowerCase );
                        } )
                        .map( (stringCommandEntry) -> '/' + stringCommandEntry.getKey() )
                        .collect( Collectors.toList() ) );
                commands.sort( null );
                con.setLastCommandTabbed( null );
            }
        }

        TabCompleteResponseEvent tabCompleteResponseEvent = new TabCompleteResponseEvent( server, con, new ArrayList<>( commands ) );
        if ( !bungee.getPluginManager().callEvent( tabCompleteResponseEvent ).isCancelled() )
        {
            // Take action only if modified
            if ( !commands.equals( tabCompleteResponseEvent.getSuggestions() ) )
            {
                if ( tabCompleteResponse.getCommands() != null )
                {
                    // Classic style
                    tabCompleteResponse.setCommands( tabCompleteResponseEvent.getSuggestions() );
                } else
                {
                    // Brigadier style
                    final StringRange range = tabCompleteResponse.getSuggestions().getRange();
                    tabCompleteResponse.setSuggestions( new Suggestions( range, Lists.transform( tabCompleteResponseEvent.getSuggestions(), new Function<String, Suggestion>()
                    {
                        @Override
                        public Suggestion apply(String input)
                        {
                            return new Suggestion( range, input );
                        }
                    } ) ) );
                }
            }

            con.unsafe().sendPacket( tabCompleteResponse );
        }

        throw CancelSendSignal.INSTANCE;
    }

    @Override
    public void handle(BossBar bossBar)
    {
        switch ( bossBar.getAction() )
        {
            // Handle add bossbar
            case 0:
                con.getSentBossBars().add( bossBar.getUuid() );
                break;
            // Handle remove bossbar
            case 1:
                con.getSentBossBars().remove( bossBar.getUuid() );
                break;
        }
    }

    @Override
    public void handle(Respawn respawn)
    {
        con.setDimension( respawn.getDimension() );
    }

    @Override
    public void handle(Commands commands) throws Exception
    {
        boolean modified = false;

        for ( Map.Entry<String, Command> command : bungee.getPluginManager().getCommands() )
        {
            if ( !bungee.getDisabledCommands().contains( command.getKey() ) && command.getValue().hasPermission( con ) )
            {
                boolean insertDummy = true;

                CommandNode child = commands.getRoot().getChild( command.getKey() );
                if ( child != null )
                {
                    if ( command.getValue() instanceof TabExecutor )
                    {
                        // Allow Bungee command to handle tab completion rather than Brigadier
                        commands.getRoot().getChildren().remove( child );
                    } else
                    {
                        insertDummy = false;
                    }
                }

                if ( insertDummy )
                {
                    CommandNode dummy = LiteralArgumentBuilder.literal( command.getKey() ).executes( DUMMY_COMMAND )
                            .then( RequiredArgumentBuilder.argument( "args", StringArgumentType.greedyString() )
                                    .suggests( Commands.SuggestionRegistry.ASK_SERVER ).executes( DUMMY_COMMAND ) )
                            .build();
                    commands.getRoot().addChild( dummy );

                    modified = true;
                }
            }
        }

        if ( modified )
        {
            con.unsafe().sendPacket( commands );
            throw CancelSendSignal.INSTANCE;
        }
    }

    @Override
    public void handle(ServerData serverData) throws Exception
    {
        // 1.19.4 doesn't allow empty MOTD and we probably don't want to simulate a ping event to get the "correct" one
        // serverData.setMotd( null );
        // serverData.setIcon( null );
        // con.unsafe().sendPacket( serverData );
        throw CancelSendSignal.INSTANCE;
    }

    @Override
    public void handle(Login login) throws Exception
    {
        Preconditions.checkState( !receivedLogin, "Not expecting login" );

        receivedLogin = true;
        ServerConnector.handleLogin( bungee, server.getCh(), con, server.getInfo(), null, server, login );

        throw CancelSendSignal.INSTANCE;
    }

    @Override
    public void handle(FinishConfiguration finishConfiguration) throws Exception
    {
        Runnable finish = () ->
        {
            con.unsafe().sendPacket( finishConfiguration );
            con.sendQueuedPackets();
        };
        // fire the event here as we can keep the connection alive pre 1.20.5.
        // for newer clients use the KnownPacks packet.
        if ( con.getPendingConnection().getVersion() <= ProtocolConstants.MINECRAFT_1_20_3 )
        {
            callConfigEvent( finish );
        } else
        {
            finish.run();
        }

        throw CancelSendSignal.INSTANCE;
    }

    @Override
    public void handle(KnownPacks knownPacks) throws Exception
    {
        // call PlayerConfiguration event here.
        // For older clients its called when FinishConfiguration is received.
        callConfigEvent( () -> con.unsafe().sendPacket( knownPacks ) );
        throw CancelSendSignal.INSTANCE;
    }

    @Override
    public void handle(BundleDelimiter bundleDelimiter) throws Exception
    {
        con.toggleBundling();
    }

    @Override
    public void handle(ServerLinks serverLinks) throws Exception
    {
        List<ServerLink> apiLinks = new ArrayList<>();
        for ( ServerLinks.Link link : serverLinks.getLinks() )
        {
            if ( link.getType().isLeft() )
            {
                apiLinks.add( new ServerLink( ServerLink.LinkType.values()[link.getType().getLeft()], link.getUrl() ) );
            } else
            {
                apiLinks.add( new ServerLink( link.getType().getRight(), link.getUrl() ) );
            }
        }
        // a copy is needed because if event handlers add to the current list
        // event.getServerLinks().equals will return true
        // thus not update with the new server links
        ServerSendServerLinksEvent event = bungee.getPluginManager().callEvent( new ServerSendServerLinksEvent( con, server.getInfo(), new ArrayList<>( apiLinks ) ) );
        if ( event.isCancelled() )
        {
            // do not send links if cancelled
            throw CancelSendSignal.INSTANCE;
        }
        if ( !event.getServerLinks().equals( apiLinks ) )
        {
            // the links have changed, resend a new packet
            con.sendServerLinks( event.getServerLinks() );
            throw CancelSendSignal.INSTANCE;
        }
    }

    @Override
    public String toString()
    {
        return "[" + con.getName() + "] <-> DownstreamBridge <-> [" + server.getInfo().getName() + "]";
    }

    // this method is used for event execution
    // if this connection is disconnected during an event-call, the original callback is not called
    // if the event was executed async, we execute the callback on the eventloop again
    // otherwise netty will schedule any pipeline related call by itself, this decreases performance
    private <T> Callback<T> eventLoopCallback(Callback<T> callback)
    {
        return (result, error) ->
        {
            server.getCh().scheduleIfNecessary( () ->
            {
                if ( server.getCh().isClosing() || con.getCh().isClosing() )
                {
                    return;
                }

                if ( !server.getInfo().equals( con.getServer().getInfo() ) )
                {
                    return;
                }

                callback.done( result, error );
            } );
        };
    }

    private void callConfigEvent(Runnable runnable)
    {
        PlayerConfigurationEvent event = new PlayerConfigurationEvent(
                con,
                server.isFirstLogin() ? PlayerConfigurationEvent.Reason.LOGIN : PlayerConfigurationEvent.Reason.RECONFIGURE,
                eventLoopCallback( (result, error) -> runnable.run() )
        );
        server.setFirstLogin( false );
        bungee.getPluginManager().callEvent( event );
    }
}
