package com.example.coincoinlecture.model

import java.util.UUID

// Une catégorie = un rayon / une étagère nommée par l'utilisateur (ex. "Romans", "BD").
data class Category(val id: String, val name: String)

// Une pièce de la maison (ex. "Salon", "Bureau"), qui contient des catégories.
data class Room(
    val id: String,
    val name: String,
    val categories: List<Category> = emptyList()
)

// Un étage (ex. "Rez-de-chaussée", "Étage"), qui contient des pièces.
data class Floor(
    val id: String,
    val name: String,
    val rooms: List<Room> = emptyList()
)

// La maison de l'utilisateur : étages > pièces > catégories.
// Stockée dans un seul document Firestore : Users/{uid}/House/layout
data class House(val floors: List<Floor> = emptyList()) {

    val isEmpty: Boolean get() = floors.isEmpty()

    // ids de toutes les catégories existantes (sert à repérer les livres "non rangés")
    val allCategoryIds: Set<String>
        get() = floors.flatMap { f -> f.rooms.flatMap { r -> r.categories.map { it.id } } }.toSet()

    // étage + pièce + catégorie d'une catégorie donnée
    fun locate(categoryId: String?): Triple<Floor, Room, Category>? {
        if (categoryId == null) return null
        floors.forEach { f ->
            f.rooms.forEach { r ->
                r.categories.firstOrNull { it.id == categoryId }?.let { return Triple(f, r, it) }
            }
        }
        return null
    }

    fun findRoom(roomId: String): Pair<Floor, Room>? {
        floors.forEach { f ->
            f.rooms.firstOrNull { it.id == roomId }?.let { return f to it }
        }
        return null
    }

    // ------------------------------------------------------------ modifications
    // Chaque fonction renvoie une NOUVELLE maison (rien n'est modifié sur place).

    fun addFloor(name: String): House {
        val n = name.trim()
        if (n.isEmpty()) return this
        return copy(floors = floors + Floor(newId(), n))
    }

    fun renameFloor(floorId: String, name: String): House {
        val n = name.trim()
        if (n.isEmpty()) return this
        return copy(floors = floors.map { if (it.id == floorId) it.copy(name = n) else it })
    }

    fun deleteFloor(floorId: String): House =
        copy(floors = floors.filter { it.id != floorId })

    fun addRoom(floorId: String, name: String): House {
        val n = name.trim()
        if (n.isEmpty()) return this
        return copy(floors = floors.map {
            if (it.id == floorId) it.copy(rooms = it.rooms + Room(newId(), n)) else it
        })
    }

    fun renameRoom(roomId: String, name: String): House {
        val n = name.trim()
        if (n.isEmpty()) return this
        return mapRooms { if (it.id == roomId) it.copy(name = n) else it }
    }

    fun deleteRoom(roomId: String): House =
        copy(floors = floors.map { f -> f.copy(rooms = f.rooms.filter { it.id != roomId }) })

    fun addCategory(roomId: String, name: String, id: String = newId()): House {
        val n = name.trim()
        if (n.isEmpty()) return this
        return mapRooms {
            if (it.id == roomId) it.copy(categories = it.categories + Category(id, n)) else it
        }
    }

    fun renameCategory(categoryId: String, name: String): House {
        val n = name.trim()
        if (n.isEmpty()) return this
        return mapRooms { r ->
            r.copy(categories = r.categories.map { if (it.id == categoryId) it.copy(name = n) else it })
        }
    }

    fun deleteCategory(categoryId: String): House =
        mapRooms { r -> r.copy(categories = r.categories.filter { it.id != categoryId }) }

    private fun mapRooms(change: (Room) -> Room): House =
        copy(floors = floors.map { f -> f.copy(rooms = f.rooms.map(change)) })

    // ------------------------------------------------------------ Firestore

    fun toMap(): Map<String, Any?> = mapOf(
        "floors" to floors.map { f ->
            mapOf(
                "id" to f.id,
                "name" to f.name,
                "rooms" to f.rooms.map { r ->
                    mapOf(
                        "id" to r.id,
                        "name" to r.name,
                        "categories" to r.categories.map { c ->
                            mapOf("id" to c.id, "name" to c.name)
                        }
                    )
                }
            )
        }
    )

    companion object {
        private fun newId() = UUID.randomUUID().toString()

        fun fromMap(raw: Map<String, Any?>?): House {
            val floors = (raw?.get("floors") as? List<*>).orEmpty().mapNotNull { f ->
                val fm = f as? Map<*, *> ?: return@mapNotNull null
                Floor(
                    id = fm["id"] as? String ?: return@mapNotNull null,
                    name = fm["name"] as? String ?: "",
                    rooms = (fm["rooms"] as? List<*>).orEmpty().mapNotNull { r ->
                        val rm = r as? Map<*, *> ?: return@mapNotNull null
                        Room(
                            id = rm["id"] as? String ?: return@mapNotNull null,
                            name = rm["name"] as? String ?: "",
                            categories = (rm["categories"] as? List<*>).orEmpty().mapNotNull { c ->
                                val cm = c as? Map<*, *> ?: return@mapNotNull null
                                Category(
                                    id = cm["id"] as? String ?: return@mapNotNull null,
                                    name = cm["name"] as? String ?: ""
                                )
                            }
                        )
                    }
                )
            }
            return House(floors)
        }
    }
}
