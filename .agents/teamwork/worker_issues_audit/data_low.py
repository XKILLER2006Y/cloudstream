# data_low.py - 1 newly discovered Low priority issue (UI-06)

LOW_CHECKLIST = [
    "- [ ] **[ISSUE-UI-06]** Activity Re-Entrant ViewModel Lookup Overhead on Every View Tag Inflation (`MainActivity.kt:884-890`)"
]

LOW_SPECS = """
---

#### - [ ] [ISSUE-UI-06] Activity Re-Entrant ViewModel Lookup Overhead on Every View Tag Inflation
- **File Path & Line Number(s)**: `app/src/main/java/com/lagradost/cloudstream3/MainActivity.kt:884-890`
- **Domain / Category**: UI Components, TV Navigation & Leaks (UI Performance / Architecture)
- **Severity & Priority**: **Low**
- **Description**: `onCreateView` is called by Android's layout inflater for every single view tag encountered during XML inflation. In `MainActivity.kt`, declaring `val resViewModel: ResultViewModel2 by viewModels()` and `val syncViewModel: SyncViewModel by viewModels()` inside `onCreateView()` allocates delegate objects and evaluates ViewModel store lookups on every single inflated tag in the view hierarchy, creating unnecessary object allocations and CPU overhead in the layout inflation hot path.
- **Verbatim Evidence / Code Snippet / Error Log**:
  ```kotlin
  // app/src/main/java/com/lagradost/cloudstream3/MainActivity.kt:884-890
  override fun onCreateView(name: String, context: Context, attrs: AttributeSet): View? {
      val resViewModel: ResultViewModel2 by viewModels()
      val syncViewModel: SyncViewModel by viewModels()
      return super.onCreateView(name, context, attrs)
  }
  ```
- **Reproduction / Trigger**: Inflate complex XML screens such as Home or Search. `onCreateView` executes dozens of times per layout, creating throwaway ViewModel delegate instances on each tag.
- **Impact Analysis**: Minor layout inflation slowdown and short-lived GC allocations during screen loading.
- **Recommended Fix**:
  Move `resViewModel` and `syncViewModel` to class-level properties of `MainActivity`:
  ```kotlin
  class MainActivity : BaseActivity() {
      private val resViewModel: ResultViewModel2 by viewModels()
      private val syncViewModel: SyncViewModel by viewModels()
      ...
  ```
- **Verification Command / Method**:
  Verify `MainActivity.kt:884` does not instantiate ViewModel property delegates inside `onCreateView()`.
"""
