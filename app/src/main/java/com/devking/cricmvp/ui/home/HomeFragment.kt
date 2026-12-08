package com.devking.cricmvp.ui.home

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.devking.cricmvp.R
import com.devking.cricmvp.databinding.FragmentHomeBinding

/**
 * Home screen. For now it only shows an empty state; Task 8 adds the match history list.
 *
 * MVVM role: this is the VIEW layer. A Fragment only draws things and forwards clicks.
 * It will get a HomeViewModel later, which holds the data.
 *
 * KOTLIN NOTES (first time these appear in the project):
 *
 * - `class HomeFragment : Fragment()`  ->  Java: `public class HomeFragment extends Fragment`.
 *   Kotlin uses `:` for both "extends" and "implements". The `()` calls the parent's constructor.
 *   Classes are `public` and `final` by default in Kotlin (Java's default is package-private, non-final).
 *
 * - `override fun` -> Java's `@Override public void`. In Kotlin `override` is a required keyword,
 *   not an optional annotation, so you can't accidentally fail to override.
 */
class HomeFragment : Fragment() {

    /*
     * VIEWBINDING + NULL SAFETY
     *
     * `var` = a variable that can be reassigned (like a normal Java field).
     * `val` = read-only, assigned once (like Java `final`).
     *
     * `FragmentHomeBinding?` - the `?` means "this can be null". Kotlin types are NOT
     * nullable unless you add `?`. The compiler then forces you to handle null before
     * using it, which removes most NullPointerExceptions. In Java every object can be null.
     *
     * Why nullable here: a Fragment's views are destroyed (onDestroyView) while the Fragment
     * object itself can live on (e.g. in the back stack). Holding the binding after that
     * would leak the old views, so we set it back to null.
     */
    private var _binding: FragmentHomeBinding? = null

    /*
     * A read-only PROPERTY with a custom getter: every time code reads `binding`,
     * `get() = _binding!!` runs. `!!` means "I promise it's not null; crash if it is".
     * We only use `binding` between onCreateView and onDestroyView, where it's always set.
     * Java equivalent: private FragmentHomeBinding getBinding() { return Objects.requireNonNull(_binding); }
     */
    private val binding get() = _binding!!

    /*
     * Parameters are written `name: Type` (type after the name, opposite of Java).
     * `container: ViewGroup?` can be null; `inflater: LayoutInflater` cannot.
     * `: View` after the parentheses is the return type.
     */
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        // FragmentHomeBinding was generated from fragment_home.xml by ViewBinding.
        _binding = FragmentHomeBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        // Navigate along the arrow declared in nav_graph.xml (home -> new match).
        binding.newMatch.setOnClickListener {
            findNavController().navigate(R.id.action_home_to_newMatch)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null // release the views so they can be garbage collected
    }
}
