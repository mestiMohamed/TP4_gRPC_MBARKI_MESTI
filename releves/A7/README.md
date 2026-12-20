# A7 — Compatibilité de l’ancienne agence avec le nouvel hôtel

Le [contrat avant A7](hotel-avant-A7.proto.txt) correspond à A1. Le nouvel hôtel ajoute le champ `bool petit_dejeuner_inclus = 6` à `Offre`. La chambre double 7 inclut le petit déjeuner et la chambre simple 1 conserve la valeur `false`. Le stub actuel a vérifié ces deux valeurs.

L’agence historique a été construite depuis le commit `c202ca8` avec le contrat initial. Le même exécutable a servi aux essais avant et après l’évolution de l’hôtel. Le test final utilise le code hôtel du commit `c211161`, une base H2 vierge et un port local alloué dynamiquement.

| Serveur interrogé par l’agence historique | Offre | Prix total | Incidents |
|---|---:|---:|---:|
| Hôtel avec le contrat initial | 7 | 21 600 centimes | 0 |
| Hôtel A7 | 7 | 21 600 centimes | 0 |

L’ancienne agence continue de lire les champs connus. Elle ignore le champ 6 à l’affichage. Voir le [relevé côté agence](02-ancienne-agence-nouvel-hotel.txt) et les [empreintes vérifiées](03-empreintes.txt).

## Reproduire l’essai

Construire le contrat et l’hôtel avec les commandes du [README hôtel](../../source/hotel/README.md), puis lancer l’hôtel sur le port 9101. Dans le dossier contenant l’ancien exécutable, lancer celle-ci avec son propre contrat embarqué.

```powershell
java -jar agence-ancien-contrat.jar '--agence.hotels[0].nom=peyrou' '--agence.hotels[0].cible=localhost:9101'
```

Cette version de l’agence recherche du 10 au 12 janvier 2027 pour deux personnes. Pour reproduire son résultat avec ce binaire, les dates doivent être valides et libres.

## Changements incompatibles

`EvolutionContratTest` confirme qu’un ancien descripteur conserve le prix à 21 600 centimes et voit le champ 6 comme inconnu. Dans deux variantes séparées, renuméroter le champ prix de 5 à 15 ou remplacer son type entier par une chaîne donne un prix lu à zéro sans exception. Lors des prochaines évolutions, conserver les numéros et types publiés, introduire les champs à des numéros libres et réserver les anciens noms et numéros retirés.
