package common.protocol.messageCommon;

import com.google.gson.*;
import common.model.FileInfo;
import common.protocol.clientServerMessages.*;
import common.protocol.serverClientMessages.*;
import java.lang.reflect.Type;
import java.util.List;

/**
 * Adaptador personalizado para polimorfismo da interface Message.
 * Lê o campo "type" para decidir qual record instanciar.
 */
public class MessageAdapter implements JsonSerializer<Message>, JsonDeserializer<Message> {

    @Override public JsonElement serialize (Message src, Type typeOfSrc, JsonSerializationContext context) {

        JsonObject json = new JsonObject();

        json.addProperty("type", src.getType().name());

        switch (src) {

            case LoginRequest r -> json.addProperty("nickname", r.nickname());

            case ChatMessage m -> json.addProperty("text", m.text());

            case UploadRequest u -> {

                json.addProperty("fileName", u.fileName());

                json.addProperty("fileSize", u.fileSize());
            }

            case DownloadRequest d -> json.addProperty("fileName", d.fileName());

            case LogoutRequest l -> {
                // sem campos adicionais
            }

            case LoginResponse l -> {

                json.addProperty("accepted", l.accepted());

                json.addProperty("assignedNickname", l.assignedNickname());

                json.addProperty("errorMessage", l.errorMessage());
            }

            case BroadcastMessage b -> {

                json.addProperty("sender", b.sender());

                json.addProperty("timestamp", b.timestamp());

                json.addProperty("text", b.text());

                json.addProperty("systemMessage", b.systemMessage());
            }

            case UsersMessage u -> json.add("nicknames", context.serialize(u.nicknames()));

            case UploadResponse u -> {

                json.addProperty("accepted", u.accepted());

                json.addProperty("errorMessage", u.errorMessage());
            }

            case NewFileMessage n -> {

                json.addProperty("fileName", n.fileName());

                json.addProperty("fileSize", n.fileSize());

                json.addProperty("authorNickname", n.authorNickname());
            }

            case FileListMessage f -> json.add("files", context.serialize(f.files()));

            case DownloadResponse d -> {

                json.addProperty("accepted", d.accepted());

                json.addProperty("fileName", d.fileName());

                json.addProperty("fileSize", d.fileSize());

                json.addProperty("errorMessage", d.errorMessage());
            }

            case ErrorMessage e -> {

                json.addProperty("code", e.code());

                json.addProperty("message", e.message());
            }

            default -> throw new IllegalStateException("O método serialize foi usado em um caso não coberto.");
        }

        return json;
    }



    @Override public Message deserialize(JsonElement json, Type typeOfT, JsonDeserializationContext context) {

        JsonObject obj = json.getAsJsonObject();

        MessageType type = MessageType.valueOf(obj.get("type").getAsString());

        return switch (type) {

            case LOGIN -> new LoginRequest(obj.get("nickname").getAsString());

            case MSG -> new ChatMessage(obj.get("text").getAsString());

            case UPLOAD_REQUEST -> new UploadRequest(

                    obj.get("fileName").getAsString(),

                    obj.get("fileSize").getAsLong()
            );

            case DOWNLOAD_REQUEST -> new DownloadRequest(obj.get("fileName").getAsString());

            case LOGOUT -> new LogoutRequest();

            case LOGIN_RESPONSE -> new LoginResponse(

                    obj.get("accepted").getAsBoolean(),

                    obj.get("assignedNickname").getAsString(),

                    obj.get("errorMessage") != null? obj.get("errorMessage").getAsString() : null
            );

            case BROADCAST -> new BroadcastMessage(

                    obj.get("sender").getAsString(),

                    obj.get("timestamp").getAsLong(),

                    obj.get("text").getAsString(),

                    obj.get("systemMessage").getAsBoolean()
            );

            case USERS -> new UsersMessage(context.deserialize(obj.get("nicknames"), new com.google.gson.reflect.TypeToken<List<String>>(){}.getType()));

            case UPLOAD_RESPONSE -> new UploadResponse(

                    obj.get("accepted").getAsBoolean(),

                    obj.get("errorMessage") != null? obj.get("errorMessage").getAsString() : null
            );

            case NEW_FILE -> new NewFileMessage(

                    obj.get("fileName").getAsString(),

                    obj.get("fileSize").getAsLong(),

                    obj.get("authorNickname").getAsString()
            );

            case FILE_LIST -> new FileListMessage(

                    context.deserialize(obj.get("files"),
                            new com.google.gson.reflect.TypeToken<List<FileInfo>>(){}.getType())
            );

            case DOWNLOAD_RESPONSE -> new DownloadResponse(

                    obj.get("accepted").getAsBoolean(),

                    obj.get("fileName") != null? obj.get("fileName").getAsString() : null,

                    obj.get("fileSize").getAsLong(),

                    obj.get("errorMessage") != null? obj.get("errorMessage").getAsString() : null
            );

            case ERROR -> new ErrorMessage(

                    obj.get("code").getAsString(),

                    obj.get("message").getAsString()
            );
        };
    }
}