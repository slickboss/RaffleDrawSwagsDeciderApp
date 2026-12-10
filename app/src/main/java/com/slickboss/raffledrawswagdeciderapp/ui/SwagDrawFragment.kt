package com.slickboss.raffledrawswagdeciderapp.ui

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.OvershootInterpolator
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import com.google.android.material.chip.Chip
import com.google.android.material.snackbar.Snackbar
import com.slickboss.raffledrawswagdeciderapp.R
import com.slickboss.raffledrawswagdeciderapp.databinding.FragmentSwagDrawBinding
import com.slickboss.raffledrawswagdeciderapp.viewmodel.RaffleViewModel
import java.util.Random

class SwagDrawFragment : Fragment() {

    private var _binding: FragmentSwagDrawBinding? = null
    private val binding get() = _binding!!

    private val viewModel: RaffleViewModel by activityViewModels()
    private val random = Random()
    private var isShuffling = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentSwagDrawBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupObservers()
        setupListeners()
    }

    private fun setupObservers() {
        viewModel.swagPool.observe(viewLifecycleOwner) { list ->
            renderSwagChips(list)
        }

        viewModel.winningSwag.observe(viewLifecycleOwner) { winner ->
            if (winner != null) {
                binding.tvSwagWinnerText.text = winner
                binding.tvSwagEmoji.text = "🏆"
            }
        }
    }

    private fun setupListeners() {
        // Add Swag Item
        binding.btnAddSwag.setOnClickListener {
            val name = binding.etSwagName.text.toString().trim()
            if (name.isEmpty()) {
                binding.inputLayoutSwag.error = "Please enter a prize name"
                return@setOnClickListener
            }
            binding.inputLayoutSwag.error = null
            viewModel.addSwagItem(name)
            binding.etSwagName.text?.clear()
            Snackbar.make(binding.root, "Added '$name' to swag pool!", Snackbar.LENGTH_SHORT).show()
        }

        // Decide Swag Winner Button
        binding.btnDecideSwag.setOnClickListener {
            startSwagDrawAnimation()
        }

        // Reset Defaults
        binding.btnResetSwag.setOnClickListener {
            viewModel.resetSwagPool()
            binding.tvSwagWinnerText.text = "Tap Decide Again to Pick!"
            binding.tvSwagEmoji.text = "🎁"
            Snackbar.make(binding.root, "Swag pool reset to default items!", Snackbar.LENGTH_SHORT).show()
        }
    }

    private fun renderSwagChips(list: List<String>) {
        binding.chipGroupSwag.removeAllViews()

        if (list.isEmpty()) {
            binding.tvEmptySwag.visibility = View.VISIBLE
            binding.tvSwagPoolTitle.text = "CURRENT SWAG POOL (0)"
            return
        }

        binding.tvEmptySwag.visibility = View.GONE
        binding.tvSwagPoolTitle.text = "CURRENT SWAG POOL (${list.size})"

        for (item in list) {
            val chip = Chip(requireContext()).apply {
                text = item
                setTextColor(ContextCompat.getColor(requireContext(), R.color.text_main))
                isCloseIconVisible = true
                closeIconTint = ContextCompat.getColorStateList(requireContext(), R.color.text_muted)
                chipBackgroundColor = ContextCompat.getColorStateList(requireContext(), R.color.chip_bg)
                chipStrokeColor = ContextCompat.getColorStateList(requireContext(), R.color.chip_stroke)
                chipStrokeWidth = 2f
                setOnCloseIconClickListener {
                    viewModel.removeSwagItem(item)
                }
            }
            binding.chipGroupSwag.addView(chip)
        }
    }

    private fun startSwagDrawAnimation() {
        if (isShuffling) return

        val pool = viewModel.swagPool.value.orEmpty()
        if (pool.isEmpty()) {
            Snackbar.make(binding.root, "Swag pool is empty! Add a prize first.", Snackbar.LENGTH_LONG).show()
            return
        }

        isShuffling = true
        binding.btnDecideSwag.isEnabled = false
        binding.btnDecideSwag.text = "🎲 SHUFFLING..."

        val handler = Handler(Looper.getMainLooper())
        var shuffleCount = 0
        val maxShuffles = 12
        val emojis = listOf("🎲", "🎁", "🎉", "🏆", "✨")

        val runnable = object : Runnable {
            override fun run() {
                if (shuffleCount < maxShuffles) {
                    val randomItem = pool[random.nextInt(pool.size)]
                    binding.tvSwagWinnerText.text = randomItem
                    binding.tvSwagEmoji.text = emojis[shuffleCount % emojis.size]

                    val scaleX = ObjectAnimator.ofFloat(binding.tvSwagWinnerText, "scaleX", 0.95f, 1.05f)
                    val scaleY = ObjectAnimator.ofFloat(binding.tvSwagWinnerText, "scaleY", 0.95f, 1.05f)
                    AnimatorSet().apply {
                        duration = 90
                        playTogether(scaleX, scaleY)
                        start()
                    }

                    shuffleCount++
                    handler.postDelayed(this, 100)
                } else {
                    val winner = viewModel.performSwagDraw()
                    if (winner != null) {
                        binding.tvSwagWinnerText.text = winner
                        binding.tvSwagEmoji.text = "🏆"
                    }
                    binding.btnDecideSwag.text = "🎲 DECIDE AGAIN"
                    binding.btnDecideSwag.isEnabled = true
                    isShuffling = false

                    animateWinnerCard()
                }
            }
        }
        handler.post(runnable)
    }

    private fun animateWinnerCard() {
        val scaleX = ObjectAnimator.ofFloat(binding.cardSwagWinner, "scaleX", 0.92f, 1.04f, 1.0f)
        val scaleY = ObjectAnimator.ofFloat(binding.cardSwagWinner, "scaleY", 0.92f, 1.04f, 1.0f)
        val textScaleX = ObjectAnimator.ofFloat(binding.tvSwagWinnerText, "scaleX", 0.8f, 1.15f, 1.0f)
        val textScaleY = ObjectAnimator.ofFloat(binding.tvSwagWinnerText, "scaleY", 0.8f, 1.15f, 1.0f)

        AnimatorSet().apply {
            duration = 450
            interpolator = OvershootInterpolator(2.0f)
            playTogether(scaleX, scaleY, textScaleX, textScaleY)
            start()
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
