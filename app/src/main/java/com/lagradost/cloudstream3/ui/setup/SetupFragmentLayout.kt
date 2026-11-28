package com.lagradost.cloudstream3.ui.setup

import android.view.View
import android.widget.AbsListView
import android.widget.ArrayAdapter
import androidx.core.content.edit
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import androidx.preference.PreferenceManager
import com.lagradost.cloudstream3.CloudStreamApp.Companion.setKey
import com.lagradost.cloudstream3.R
import com.lagradost.cloudstream3.databinding.FragmentSetupLayoutBinding
import com.lagradost.cloudstream3.mvvm.safe
import com.lagradost.cloudstream3.ui.BaseFragment
import com.lagradost.cloudstream3.ui.settings.Globals.updateTv
import com.lagradost.cloudstream3.utils.UIHelper.fixSystemBarsPadding

class SetupFragmentLayout : BaseFragment<FragmentSetupLayoutBinding>(
    BaseFragment.BindingCreator.Inflate(FragmentSetupLayoutBinding::inflate)
) {

    override fun fixLayout(view: View) {
        fixSystemBarsPadding(view)
    }

    override fun onBindingCreated(binding: FragmentSetupLayoutBinding) {
        safe {
            val ctx = context ?: return@safe

            val settingsManager = PreferenceManager.getDefaultSharedPreferences(ctx)

            val prefNames = resources.getStringArray(R.array.app_layout)
            val prefValues = resources.getIntArray(R.array.app_layout_values)

            val currentLayout =
                settingsManager.getInt(getString(R.string.app_layout_key), -1)

            val arrayAdapter =
                ArrayAdapter<String>(ctx, R.layout.sort_bottom_single_choice)

            arrayAdapter.addAll(prefNames.toList())
            var layoutChanged = false

            binding.apply {
                listview1.adapter = arrayAdapter
                listview1.choiceMode = AbsListView.CHOICE_MODE_SINGLE
                prefValues.indexOf(currentLayout).takeIf { it >= 0 }?.let { index ->
                    listview1.setItemChecked(index, true)
                    listview1.setSelection(index)
                }

                listview1.setOnItemClickListener { _, _, position, _ ->
                    settingsManager.edit {
                        putInt(getString(R.string.app_layout_key), prefValues[position])
                    }
                    listview1.setItemChecked(position, true)
                    activity?.updateTv()
                    layoutChanged = true
                }

                nextBtt.setOnClickListener {
                    setKey(HAS_DONE_SETUP_KEY, true)
                    val act = activity
                    val navOptions = NavOptions.Builder()
                        .setPopUpTo(R.id.navigation_home, true)
                        .setLaunchSingleTop(true)
                        .build()
                    safe {
                        findNavController().navigate(R.id.navigation_home, null, navOptions)
                    }
                    if (layoutChanged) {
                        layoutChanged = false
                        act?.window?.decorView?.post {
                            if (!act.isFinishing && !act.isDestroyed) {
                                act.recreate()
                            }
                        }
                    }
                }

                prevBtt.setOnClickListener {
                    safe { findNavController().popBackStack() }
                }

                nextBtt.post { nextBtt.requestFocus() }
            }
        }
    }
}
