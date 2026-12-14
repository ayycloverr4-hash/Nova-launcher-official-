"""Code changes that go with Uranium's screen layouts in uranium_overlay/."""
J = "com/movtery/zalithlauncher/"


def apply(root, java, res):
    def sub(path, old, new):
        f = root / (java + path)
        text = f.read_text(encoding="utf-8")
        if text.count(old) != 1:
            raise SystemExit(f"uranium_screens: {path}: {text.count(old)} matches for {old[:60]!r}")
        f.write_text(text.replace(old, new), encoding="utf-8")

    account = J + "ui/fragment/AccountFragment.kt"
    sub(account, "accountTypeTab.observeIndexChange { _, toIndex, _, fromUser ->",
        "fun pickLogin(toIndex: Int, fromUser: Boolean) {")
    sub(account, "            addServer.setOnClickListener(this@AccountFragment)\n",
        '''            accountTypeTab.observeIndexChange { _, toIndex, _, fromUser -> pickLogin(toIndex, fromUser) }
            // Uranium's three cards. Extra servers added with the menu still use the tab row.
            accountTypeTab.visibility = View.INVISIBLE
            cardMicrosoft.setOnClickListener { pickLogin(0, true) }
            cardLocal.setOnClickListener { pickLogin(1, true) }
            cardElyby.setOnClickListener {
                val index = mOtherServerList.indexOfFirst { it.serverName == "Ely.by" }
                if (index >= 0) pickLogin(index + 2, true)
                else Toast.makeText(context, "Ely.by is not in your server list", Toast.LENGTH_SHORT).show()
            }
            addServer.setOnClickListener(this@AccountFragment)
''')
    sub(account, "accountsRecycler.layoutManager = LinearLayoutManager(context)",
        "accountsRecycler.layoutManager = LinearLayoutManager(context, LinearLayoutManager.HORIZONTAL, false)")
    sub(account, "                binding.accountTypeTab.addView(view)\n            }\n",
        '''                binding.accountTypeTab.addView(view)
            }
            binding.accountTypeTab.visibility =
                if (mOtherServerList.any { it.serverName != "Ely.by" }) View.VISIBLE else View.INVISIBLE
''')

    versions = J + "ui/fragment/VersionsListFragment.kt"
    sub(versions, "layoutManager = LinearLayoutManager(requireContext())\n                this.adapter = versionsAdapter",
        "layoutManager = androidx.recyclerview.widget.GridLayoutManager(requireContext(), 3)\n                this.adapter = versionsAdapter")
    sub(versions, "            refreshButton.setOnClickListener {\n",
        '''            foldersToggle.setOnClickListener {
                operateMainLayout.visibility =
                    if (operateMainLayout.visibility == View.VISIBLE) View.GONE else View.VISIBLE
            }
            refreshButton.setOnClickListener {
''')

    mods = J + "ui/fragment/ModsFragment.kt"
    sub(mods, "goDownloadText.setOnClickListener{ goDownloadMod() }",
        "goDownloadText.setOnClickListener{ goDownloadMod() }\n            getMods.setOnClickListener { goDownloadMod() }")

    files = J + "ui/fragment/FilesFragment.kt"
    f = root / (java + files)
    text = f.read_text(encoding="utf-8")
    anchor = "override fun onViewCreated(view: View, savedInstanceState: Bundle?) {\n"
    sub(files, anchor, anchor + '''        // Folder cards, four across.
        (binding.fileRecyclerView.getChildAt(0) as? androidx.recyclerview.widget.RecyclerView)?.layoutManager =
            androidx.recyclerview.widget.GridLayoutManager(requireContext(), 4)
''')

    adapter = J + "ui/subassembly/filelist/FileRecyclerAdapter.java"
    sub(adapter, "return new InnerHolder(ItemFileListViewBinding.inflate(LayoutInflater.from(parent.getContext()), parent, false));",
        '''LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (parent instanceof RecyclerView
                && ((RecyclerView) parent).getLayoutManager() instanceof androidx.recyclerview.widget.GridLayoutManager) {
            return new InnerHolder(ItemFileListViewBinding.bind(inflater.inflate(R.layout.item_file_grid, parent, false)));
        }
        return new InnerHolder(ItemFileListViewBinding.inflate(inflater, parent, false));''')
    sub(adapter, "            binding.name.setText(fileItemBean.name);\n",
        '''            binding.name.setText(fileItemBean.name);
            bindModToggle(fileItemBean, position);
''')
    sub(adapter, "        public void setData(FileItemBean fileItemBean, int position) {",
        '''        /** On/Off switch for files in a mods folder. */
        private void bindModToggle(FileItemBean item, int position) {
            File file = item.file;
            File folder = file == null ? null : file.getParentFile();
            boolean on = file != null && file.getName().endsWith(".jar");
            boolean off = file != null && file.getName().endsWith(".jar.disabled");
            if (isMultiSelectMode || folder == null || !folder.getName().equals("mods") || !(on || off)) {
                binding.modToggle.setVisibility(View.GONE);
                return;
            }
            binding.modToggle.setVisibility(View.VISIBLE);
            binding.modToggle.setText(on ? "On" : "Off");
            binding.modToggle.setBackgroundResource(on ? R.drawable.uranium_launch : R.drawable.uranium_outline);
            binding.modToggle.setOnClickListener(v -> {
                String path = file.getAbsolutePath();
                File target = new File(on ? path + ".disabled" : path.substring(0, path.length() - ".disabled".length()));
                if (target.exists() || !file.renameTo(target)) return;
                FileItemBean renamed = new FileItemBean(target);
                renamed.image = item.image;
                mData.set(position, renamed);
                notifyItemChanged(position);
            });
        }

        public void setData(FileItemBean fileItemBean, int position) {''')

    launcher = "net/kdt/pojavlaunch/LauncherActivity.java"
    sub(launcher, "        public void onFragmentResumed(@NonNull FragmentManager fm, @NonNull Fragment f) {\n",
        '''        public void onFragmentResumed(@NonNull FragmentManager fm, @NonNull Fragment f) {
            showScreenTitle(f);
''')
    sub(launcher, "    private final TaskCountListener mDoubleLaunchPreventionListener",
        '''    /** Header of every screen except home: Back and the screen's name. */
    private void showScreenTitle(Fragment fragment) {
        String title;
        switch (fragment.getClass().getSimpleName()) {
            case "AccountFragment": title = "Choose how to log in"; break;
            case "VersionsListFragment": title = "Versions"; break;
            case "ModsFragment": title = "Mods"; break;
            case "SettingsFragment": title = "Settings"; break;
            case "DownloadFragment": title = "Downloads"; break;
            case "ControlButtonFragment": title = "Controls"; break;
            case "FilesFragment": title = "Game folder"; break;
            case "AboutFragment": title = "About"; break;
            case "VersionSelectorFragment": title = "New version"; break;
            case "VersionManagerFragment": title = "Version settings"; break;
            default: return;
        }
        binding.appTitleText.setText("\\u2039  " + title);
        binding.appTitleText.setOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());
    }

    private final TaskCountListener mDoubleLaunchPreventionListener''')
