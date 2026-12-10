package com.slickboss.raffledrawswagdeciderapp.ui

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import android.widget.AdapterView
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.Observer
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar
import com.slickboss.raffledrawswagdeciderapp.R
import com.slickboss.raffledrawswagdeciderapp.databinding.FragmentParticipantDrawBinding
import com.slickboss.raffledrawswagdeciderapp.helper.ExcelCsvParser
import com.slickboss.raffledrawswagdeciderapp.model.ParsedTable
import com.slickboss.raffledrawswagdeciderapp.model.Participant
import com.slickboss.raffledrawswagdeciderapp.viewmodel.RaffleViewModel
import java.util.Random

class ParticipantDrawFragment : Fragment() {

    private var _binding: FragmentParticipantDrawBinding? = null
    private val binding get() = _binding!!

    private val viewModel: RaffleViewModel by activityViewModels()
    private val random = Random()
    private var isShuffling = false

    private val filePickerLauncher = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        uri?.let { handleFileImport(it) }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentParticipantDrawBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupObservers()
        setupListeners()
    }

    private fun setupObservers() {
        viewModel.participants.observe(viewLifecycleOwner) { list ->
            renderParticipantChips(list)
        }

        viewModel.selectedWinners.observe(viewLifecycleOwner) { winners ->
            if (winners.isNotEmpty()) {
                displayWinners(winners)
                binding.btnDrawAgain.visibility = View.VISIBLE
            }
        }

        viewModel.winnerCount.observe(viewLifecycleOwner) { count ->
            updateWinnerCountChipSelection(count)
        }

        viewModel.allowRepeatWinners.observe(viewLifecycleOwner) { allow ->
            if (binding.switchAllowRepeat.isChecked != allow) {
                binding.switchAllowRepeat.isChecked = allow
            }
        }

        viewModel.removeWinnersFromPool.observe(viewLifecycleOwner) { remove ->
            if (binding.switchRemoveWinners.isChecked != remove) {
                binding.switchRemoveWinners.isChecked = remove
            }
        }
    }

    private fun setupListeners() {
        // Manual Add Name
        binding.btnAddName.setOnClickListener {
            val name = binding.etName.text.toString().trim()
            if (name.isEmpty()) {
                binding.inputLayoutName.error = "Please enter a participant name"
                return@setOnClickListener
            }
            binding.inputLayoutName.error = null
            viewModel.addParticipant(name)
            binding.etName.text?.clear()
            Snackbar.make(binding.root, "Added '$name' to participants!", Snackbar.LENGTH_SHORT).show()
        }

        // Upload Excel / CSV
        binding.btnUploadExcel.setOnClickListener {
            filePickerLauncher.launch("*/*")
        }

        // Clear Pool
        binding.btnClearPool.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Clear Participant List")
                .setMessage("Are you sure you want to clear all participants from the list?")
                .setPositiveButton("Clear All") { _, _ ->
                    viewModel.clearParticipants()
                    binding.tvWinnerText.text = "Tap Decide Winner to Draw!"
                    binding.tvTrophyEmoji.text = "🏆"
                    binding.btnDrawAgain.visibility = View.GONE
                    Snackbar.make(binding.root, "Participant list cleared", Snackbar.LENGTH_SHORT).show()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        // Winner Count Chips
        binding.chip1Winner.setOnClickListener { viewModel.winnerCount.value = 1 }
        binding.chip2Winners.setOnClickListener { viewModel.winnerCount.value = 2 }
        binding.chip3Winners.setOnClickListener { viewModel.winnerCount.value = 3 }
        binding.chip5Winners.setOnClickListener { viewModel.winnerCount.value = 5 }
        binding.chipCustomWinner.setOnClickListener { showCustomWinnerCountDialog() }

        // Switches
        binding.switchAllowRepeat.setOnCheckedChangeListener { _, isChecked ->
            viewModel.allowRepeatWinners.value = isChecked
        }
        binding.switchRemoveWinners.setOnCheckedChangeListener { _, isChecked ->
            viewModel.removeWinnersFromPool.value = isChecked
        }

        // Decide Winner / Draw Again
        binding.btnDecideWinner.setOnClickListener { startWinnerDraw() }
        binding.btnDrawAgain.setOnClickListener { startWinnerDraw() }

        // View All button & header click
        binding.btnViewAll.setOnClickListener {
            if ((viewModel.participants.value?.size ?: 0) > 0) {
                showAllParticipantsModal()
            }
        }
        binding.tvParticipantCount.setOnClickListener {
            if ((viewModel.participants.value?.size ?: 0) > 0) {
                showAllParticipantsModal()
            }
        }
    }

    private fun updateWinnerCountChipSelection(count: Int) {
        when (count) {
            1 -> binding.chip1Winner.isChecked = true
            2 -> binding.chip2Winners.isChecked = true
            3 -> binding.chip3Winners.isChecked = true
            5 -> binding.chip5Winners.isChecked = true
            else -> {
                binding.chipCustomWinner.isChecked = true
                binding.chipCustomWinner.text = "$count Winners"
            }
        }
    }

    private fun showCustomWinnerCountDialog() {
        val input = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = "Enter number of winners"
        }
        AlertDialog.Builder(requireContext())
            .setTitle("Custom Number of Winners")
            .setView(input)
            .setPositiveButton("OK") { _, _ ->
                val num = input.text.toString().toIntOrNull()
                if (num != null && num > 0) {
                    viewModel.winnerCount.value = num
                } else {
                    Toast.makeText(requireContext(), "Please enter a valid positive number", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun renderParticipantChips(list: List<Participant>) {
        binding.chipGroupParticipants.removeAllViews()

        if (list.isEmpty()) {
            binding.tvEmptyParticipants.visibility = View.VISIBLE
            binding.tvParticipantCount.text = "CURRENT PARTICIPANTS (0)"
            binding.btnViewAll.visibility = View.GONE
            return
        }

        binding.tvEmptyParticipants.visibility = View.GONE
        binding.tvParticipantCount.text = "CURRENT PARTICIPANTS (${list.size})"
        binding.btnViewAll.visibility = View.VISIBLE

        val maxDisplayThreshold = 7
        val isOverflow = list.size > maxDisplayThreshold

        val displayList = if (isOverflow) list.take(6) else list

        for (participant in displayList) {
            val chip = Chip(requireContext()).apply {
                text = participant.name
                setTextColor(ContextCompat.getColor(requireContext(), R.color.text_main))
                isCloseIconVisible = true
                closeIconTint = ContextCompat.getColorStateList(requireContext(), R.color.text_muted)
                chipBackgroundColor = ContextCompat.getColorStateList(requireContext(), R.color.chip_bg)
                chipStrokeColor = ContextCompat.getColorStateList(requireContext(), R.color.chip_stroke)
                chipStrokeWidth = 2f
                if (participant.isSelected) {
                    alpha = 0.6f
                    setChipIconResource(R.drawable.ic_trophy)
                    isChipIconVisible = true
                }
                setOnCloseIconClickListener {
                    viewModel.removeParticipant(participant)
                }
            }
            binding.chipGroupParticipants.addView(chip)
        }

        if (isOverflow) {
            val remainingCount = list.size - 6
            val overflowChip = Chip(requireContext()).apply {
                text = "+ $remainingCount more... (View All)"
                chipBackgroundColor = ContextCompat.getColorStateList(requireContext(), R.color.colorPrimary)
                setTextColor(ContextCompat.getColor(requireContext(), android.R.color.white))
                isCloseIconVisible = false
                setOnClickListener {
                    showAllParticipantsModal()
                }
            }
            binding.chipGroupParticipants.addView(overflowChip)
        }
    }

    private fun showAllParticipantsModal() {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_all_participants, null)
        val tvModalTitle = dialogView.findViewById<TextView>(R.id.tvModalTitle)
        val btnModalClearAll = dialogView.findViewById<MaterialButton>(R.id.btnModalClearAll)
        val etSearch = dialogView.findViewById<EditText>(R.id.etSearchParticipant)
        val rvParticipants = dialogView.findViewById<RecyclerView>(R.id.rvAllParticipants)
        val btnClose = dialogView.findViewById<MaterialButton>(R.id.btnModalClose)

        val currentList = viewModel.participants.value.orEmpty()
        tvModalTitle.text = "All Participants (${currentList.size})"

        rvParticipants.layoutManager = LinearLayoutManager(requireContext())

        var dialogRef: AlertDialog? = null

        val adapter = ParticipantListAdapter(currentList) { participantToDelete ->
            viewModel.removeParticipant(participantToDelete)
        }
        rvParticipants.adapter = adapter

        val observer = Observer<List<Participant>> { updatedList ->
            tvModalTitle.text = "All Participants (${updatedList.size})"
            val query = etSearch.text.toString().trim().lowercase()
            val filtered = if (query.isEmpty()) updatedList else updatedList.filter { it.name.lowercase().contains(query) }
            adapter.updateList(filtered)
            if (updatedList.isEmpty()) {
                dialogRef?.dismiss()
            }
        }
        viewModel.participants.observe(viewLifecycleOwner, observer)

        etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                val query = s.toString().trim().lowercase()
                val list = viewModel.participants.value.orEmpty()
                val filtered = if (query.isEmpty()) list else list.filter { it.name.lowercase().contains(query) }
                adapter.updateList(filtered)
            }
            override fun afterTextChanged(s: Editable?) {}
        })

        btnModalClearAll.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Clear Participant List")
                .setMessage("Are you sure you want to clear all participants from the list?")
                .setPositiveButton("Clear All") { _, _ ->
                    viewModel.clearParticipants()
                    dialogRef?.dismiss()
                }
                .setNegativeButton("Cancel", null)
                .show()
        }

        dialogRef = AlertDialog.Builder(requireContext())
            .setView(dialogView)
            .setOnDismissListener {
                viewModel.participants.removeObserver(observer)
            }
            .create()

        btnClose.setOnClickListener { dialogRef.dismiss() }
        dialogRef.show()
    }

    private fun startWinnerDraw() {
        if (isShuffling) return

        val (winners, error) = viewModel.performParticipantDraw()
        if (error != null) {
            AlertDialog.Builder(requireContext())
                .setTitle("Draw Error")
                .setMessage(error)
                .setPositiveButton("OK", null)
                .show()
            return
        }

        isShuffling = true
        binding.btnDecideWinner.isEnabled = false
        binding.btnDecideWinner.text = "🎲 SHUFFLING..."

        val handler = Handler(Looper.getMainLooper())
        var shuffleCount = 0
        val maxShuffles = 12
        val pool = viewModel.participants.value.orEmpty()
        val emojis = listOf("🎲", "🎁", "🎉", "🏆", "✨")

        val runnable = object : Runnable {
            override fun run() {
                if (shuffleCount < maxShuffles) {
                    if (pool.isNotEmpty()) {
                        val temp = pool[random.nextInt(pool.size)].name
                        binding.tvWinnerText.text = temp
                    }
                    binding.tvTrophyEmoji.text = emojis[shuffleCount % emojis.size]

                    // Pulse effect
                    val scaleX = ObjectAnimator.ofFloat(binding.tvWinnerText, "scaleX", 0.95f, 1.05f)
                    val scaleY = ObjectAnimator.ofFloat(binding.tvWinnerText, "scaleY", 0.95f, 1.05f)
                    AnimatorSet().apply {
                        duration = 90
                        playTogether(scaleX, scaleY)
                        start()
                    }

                    shuffleCount++
                    handler.postDelayed(this, 100)
                } else {
                    // Reveal Final Winner(s)
                    binding.tvTrophyEmoji.text = "🏆"
                    displayWinners(winners)
                    binding.btnDrawAgain.visibility = View.VISIBLE
                    binding.btnDecideWinner.text = "🎲 DECIDE WINNER"
                    binding.btnDecideWinner.isEnabled = true
                    isShuffling = false

                    animateWinnerCard()
                }
            }
        }
        handler.post(runnable)
    }

    private fun displayWinners(winners: List<Participant>) {
        if (winners.size == 1) {
            binding.tvWinnerText.text = winners[0].name
        } else {
            val sb = StringBuilder()
            winners.forEachIndexed { idx, p ->
                sb.append("${idx + 1}. ${p.name}\n")
            }
            binding.tvWinnerText.text = sb.toString().trim()
        }
    }

    private fun animateWinnerCard() {
        val scaleX = ObjectAnimator.ofFloat(binding.cardWinner, "scaleX", 0.92f, 1.04f, 1.0f)
        val scaleY = ObjectAnimator.ofFloat(binding.cardWinner, "scaleY", 0.92f, 1.04f, 1.0f)
        val textScaleX = ObjectAnimator.ofFloat(binding.tvWinnerText, "scaleX", 0.8f, 1.15f, 1.0f)
        val textScaleY = ObjectAnimator.ofFloat(binding.tvWinnerText, "scaleY", 0.8f, 1.15f, 1.0f)

        AnimatorSet().apply {
            duration = 450
            interpolator = OvershootInterpolator(2.0f)
            playTogether(scaleX, scaleY, textScaleX, textScaleY)
            start()
        }
    }

    private fun handleFileImport(androidUri: android.net.Uri) {
        try {
            val parsedTable = ExcelCsvParser.parseUri(requireContext(), androidUri)
            showImportPreviewDialog(parsedTable)
        } catch (e: Exception) {
            AlertDialog.Builder(requireContext())
                .setTitle("Import Failed")
                .setMessage(e.message ?: "Could not parse uploaded file.")
                .setPositiveButton("OK", null)
                .show()
        }
    }

    private fun showImportPreviewDialog(table: ParsedTable) {
        val dialogView = LayoutInflater.from(requireContext()).inflate(R.layout.dialog_import_preview, null)
        val tvFileName = dialogView.findViewById<TextView>(R.id.tvFileName)
        val spinner = dialogView.findViewById<Spinner>(R.id.spinnerColumns)
        val tvSamplePreview = dialogView.findViewById<TextView>(R.id.tvSamplePreview)
        val tvTotalCountInfo = dialogView.findViewById<TextView>(R.id.tvTotalCountInfo)

        tvFileName.text = "File: ${table.fileName} (${table.rows.size} rows)"

        val adapter = ArrayAdapter(requireContext(), android.R.layout.simple_spinner_item, table.headers)
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        spinner.adapter = adapter

        var selectedColIndex = 0

        fun updatePreview(colIdx: Int) {
            val names = table.rows.mapNotNull { row ->
                if (colIdx in row.indices) row[colIdx].trim() else null
            }.filter { it.isNotEmpty() }

            val sample = names.take(5).mapIndexed { idx, name -> "${idx + 1}. $name" }.joinToString("\n")
            tvSamplePreview.text = if (sample.isNotEmpty()) sample else "No valid names in this column"
            tvTotalCountInfo.text = "Total valid names to import: ${names.size}"
        }

        spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                selectedColIndex = position
                updatePreview(selectedColIndex)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }

        updatePreview(0)

        AlertDialog.Builder(requireContext())
            .setTitle("Import Participants Preview")
            .setView(dialogView)
            .setPositiveButton("IMPORT NAMES") { _, _ ->
                val namesToImport = table.rows.mapNotNull { row ->
                    if (selectedColIndex in row.indices) row[selectedColIndex].trim() else null
                }.filter { it.isNotEmpty() }

                if (namesToImport.isNotEmpty()) {
                    viewModel.importParticipants(namesToImport)
                    Snackbar.make(binding.root, "Successfully imported ${namesToImport.size} participants!", Snackbar.LENGTH_LONG).show()
                } else {
                    Toast.makeText(requireContext(), "No names imported", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
