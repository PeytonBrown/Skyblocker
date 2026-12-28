package de.hysky.skyblocker.mixins;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

import com.google.common.collect.Iterables;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.authlib.GameProfile;
import com.mojang.authlib.properties.Property;
import org.jspecify.annotations.Nullable;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

import net.minecraft.client.renderer.PlayerSkinRenderCache;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.world.item.component.ResolvableProfile;

/**
 * Caches loaded player head skins by texture value so that already-loaded textures are reused immediately
 * under another profile or after {@link PlayerSkinRenderCache}'s cache expires.
 */
@Mixin(targets = "net.minecraft.client.renderer.PlayerSkinRenderCache$1")
public class PlayerSkinRenderCacheLoaderMixin {
	@Shadow
	@Final
	private PlayerSkinRenderCache this$0;

	@Unique
	private final Map<String, PlayerSkin> skyblocker$loadedSkins = new ConcurrentHashMap<>();

	@WrapMethod(method = "load(Lnet/minecraft/world/item/component/ResolvableProfile;)Ljava/util/concurrent/CompletableFuture;")
	private CompletableFuture<Optional<PlayerSkinRenderCache.RenderInfo>> skyblocker$reuseLoadedSkin(ResolvableProfile profile, Operation<CompletableFuture<Optional<PlayerSkinRenderCache.RenderInfo>>> original) {
		if (!profile.skinPatch().equals(PlayerSkin.Patch.EMPTY)) return original.call(profile);

		String texture = skyblocker$getTexture(profile.partialProfile());
		if (texture != null) {
			PlayerSkin cached = this.skyblocker$loadedSkins.get(texture);
			if (cached != null) {
				return CompletableFuture.completedFuture(Optional.of(this.this$0.new RenderInfo(profile.partialProfile(), cached, PlayerSkin.Patch.EMPTY)));
			}
		}

		CompletableFuture<Optional<PlayerSkinRenderCache.RenderInfo>> future = original.call(profile);
		future.thenAccept(renderInfo -> renderInfo.ifPresent(info -> {
			String loadedTexture = skyblocker$getTexture(info.gameProfile());
			if (loadedTexture != null) {
				this.skyblocker$loadedSkins.put(loadedTexture, info.playerSkin());
			}
		}));
		return future;
	}

	@Unique
	private static @Nullable String skyblocker$getTexture(GameProfile gameProfile) {
		Property property = Iterables.getFirst(gameProfile.properties().get("textures"), null);
		return property != null && !property.value().isEmpty() ? property.value() : null;
	}
}
