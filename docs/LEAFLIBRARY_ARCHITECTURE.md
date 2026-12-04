# LeafLibrary — architecture commune v0.1.0

## Configuration validée
- Bibliothèques indépendantes par application Leaf (aucun partage automatique entre modules).
- Navigateur WebView intégré avec favoris et navigation.
- Carte SD prioritaire via Storage Access Framework; repli interne si aucun dossier SD n'est autorisé.

## Module Android réutilisable
Le module Gradle `:leaflibrary` contient :
- `LeafLibraryActivity` : interface Sites / Navigateur / Applications / APK.
- `LeafLibraryStore` : persistance JSON par identifiant de module.
- `LeafSite` : modèle de favori.

Chaque application ouvre l'activité avec un identifiant stable :
```kotlin
startActivity(
    Intent(context, LeafLibraryActivity::class.java)
        .putExtra("leaf_module_id", "leaf-math")
)
```

## Stockage
Sur la carte SD choisie par l'utilisateur :
```
LeafLibrary/
  leaf-youtube-recovery/
    sites.json
    *.apk
  leaf-math/
    sites.json
    *.apk
  leaf-notes/
    sites.json
    *.apk
```
Chaque module possède son propre dossier. Si l'accès SD n'est pas configuré, la bibliothèque utilise le stockage privé de l'application jusqu'à sélection d'un dossier SD. Android conserve l'autorisation SAF persistante.

## Intégration dans une autre application Leaf
1. Copier le dossier `leaflibrary/` dans le dépôt de l'application.
2. Ajouter `include(":leaflibrary")` dans `settings.gradle.kts`.
3. Ajouter `implementation(project(":leaflibrary"))` dans les dépendances de l'application.
4. Ajouter le bouton d'accès avec un identifiant unique, par exemple `leaf-math`.
5. Le manifeste du module déclare l'activité, Internet et la visibilité des applications lançables.

## Limites et sécurité
- Android ne permet pas à une application de lancer une autre application sans son interface ou son autorisation; seules les applications lançables sont listées.
- Les APK importés sont stockés comme fichiers. L'installation passe par le gestionnaire Android et sa confirmation.
- La navigation intégrée utilise WebView; certains sites peuvent exiger un navigateur externe ou refuser les WebView.
- La liste des applications est limitée aux applications visibles via les requêtes Android autorisées.
- Les favoris sont stockés dans `sites.json`, séparément pour chaque module.
