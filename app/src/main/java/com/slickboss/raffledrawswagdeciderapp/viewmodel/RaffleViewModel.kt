package com.slickboss.raffledrawswagdeciderapp.viewmodel

import androidx.lifecycle.LiveData
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import com.slickboss.raffledrawswagdeciderapp.model.Participant
import java.util.Random

class RaffleViewModel : ViewModel() {

    private val random = Random()

    // --- Page 1: Participants State ---
    private val defaultParticipants = listOf(
        "Slick Akinrolie", "Sarah Johnson", "Zeddicus Nwanne", "John Bull", "Emily Davis",
        "Jessica Taylor", "Daniel Miller", "Anneth Wilson", "Sophia Anderson", "Robert Thomas"
    )

    private val _participants = MutableLiveData<List<Participant>>(
        defaultParticipants.map { Participant(name = it) }
    )
    val participants: LiveData<List<Participant>> = _participants

    private val _selectedWinners = MutableLiveData<List<Participant>>(emptyList())
    val selectedWinners: LiveData<List<Participant>> = _selectedWinners

    val winnerCount = MutableLiveData(1)
    val allowRepeatWinners = MutableLiveData(false)
    val removeWinnersFromPool = MutableLiveData(false)

    // --- Page 2: Swag Items State ---
    private val defaultSwagItems = listOf(
        "Kotlin T-Shirt", "Android Plush", "Dev Stickers", "Wireless Earbuds", "Coffee Mug"
    )

    private val _swagPool = MutableLiveData<List<String>>(defaultSwagItems)
    val swagPool: LiveData<List<String>> = _swagPool

    private val _winningSwag = MutableLiveData<String?>(null)
    val winningSwag: LiveData<String?> = _winningSwag

    // --- Participant Actions ---
    fun addParticipant(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val current = _participants.value.orEmpty().toMutableList()
        current.add(Participant(name = trimmed))
        _participants.value = current
    }

    fun importParticipants(names: List<String>) {
        val newParticipants = names.mapNotNull {
            val trimmed = it.trim()
            if (trimmed.isNotEmpty()) Participant(name = trimmed) else null
        }
        if (newParticipants.isEmpty()) return
        val current = _participants.value.orEmpty().toMutableList()
        current.addAll(newParticipants)
        _participants.value = current
    }

    fun removeParticipant(participant: Participant) {
        val current = _participants.value.orEmpty().toMutableList()
        current.removeAll { it.id == participant.id }
        _participants.value = current
    }

    fun clearParticipants() {
        _participants.value = emptyList()
        _selectedWinners.value = emptyList()
    }

    fun resetParticipantPool() {
        _participants.value = defaultParticipants.map { Participant(name = it) }
        _selectedWinners.value = emptyList()
    }

    fun performParticipantDraw(): Pair<List<Participant>, String?> {
        val pool = _participants.value.orEmpty()
        if (pool.isEmpty()) {
            return Pair(emptyList(), "The participant pool is empty. Please add or import names first.")
        }

        val requestedCount = winnerCount.value ?: 1
        val allowRepeat = allowRepeatWinners.value ?: false
        val removeFromPool = removeWinnersFromPool.value ?: false

        val eligible = if (allowRepeat) {
            pool
        } else {
            pool.filter { !it.isSelected }
        }

        if (eligible.isEmpty()) {
            return Pair(emptyList(), "All participants have already won! Enable 'Allow Repeat Winners' or reset the draw.")
        }

        if (!allowRepeat && requestedCount > eligible.size) {
            return Pair(emptyList(), "Requested $requestedCount unique winner(s), but only ${eligible.size} eligible participant(s) remaining.")
        }

        val shuffled = eligible.shuffled(random)
        val winners = if (allowRepeat) {
            List(requestedCount) { shuffled[random.nextInt(shuffled.size)] }
        } else {
            shuffled.take(requestedCount)
        }

        // Update selected flags / pool
        val updatedPool = pool.toMutableList()
        if (removeFromPool) {
            val winnerIds = winners.map { it.id }.toSet()
            updatedPool.removeAll { it.id in winnerIds }
        } else if (!allowRepeat) {
            val winnerIds = winners.map { it.id }.toSet()
            for (i in updatedPool.indices) {
                if (updatedPool[i].id in winnerIds) {
                    updatedPool[i] = updatedPool[i].copy(isSelected = true)
                }
            }
        }

        _participants.value = updatedPool
        _selectedWinners.value = winners
        return Pair(winners, null)
    }

    fun resetDrawStatus() {
        val current = _participants.value.orEmpty().map { it.copy(isSelected = false) }
        _participants.value = current
        _selectedWinners.value = emptyList()
    }

    // --- Swag Actions ---
    fun addSwagItem(name: String) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        val current = _swagPool.value.orEmpty().toMutableList()
        current.add(trimmed)
        _swagPool.value = current
    }

    fun removeSwagItem(item: String) {
        val current = _swagPool.value.orEmpty().toMutableList()
        current.remove(item)
        _swagPool.value = current
    }

    fun resetSwagPool() {
        _swagPool.value = defaultSwagItems
        _winningSwag.value = null
    }

    fun performSwagDraw(): String? {
        val pool = _swagPool.value.orEmpty()
        if (pool.isEmpty()) return null
        val winner = pool[random.nextInt(pool.size)]
        _winningSwag.value = winner
        return winner
    }
}
