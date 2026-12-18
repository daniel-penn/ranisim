%{!?ranisim_version: %global ranisim_version 2.7.1}
%{!?ranisim_release: %global ranisim_release 1}
%{!?ranisim_noarch: %global ranisim_noarch 1}
%global debug_package %{nil}
%global __jar_repack %{nil}

Name:           ranisim
Version:        %{ranisim_version}
Release:        %{ranisim_release}%{?dist}
Summary:        Graphical tool for designing and simulating digital logic circuits

License:        GPL-2.0-or-later
URL:            http://www.cburch.com/logisim/
Source0:        ranisim-%{version}.tar.gz

%if 0%{?ranisim_noarch}
BuildArch:      noarch
%endif

Requires:       java >= 1.8.0

%description
Ranisim is a UI-focused fork of Carl Burch's Logisim 2.7.1 that keeps the
original .circ circuit format and simulator while improving keyboard navigation,
wiring, selection, numeric attribute entry, and file-save safety.

%prep
%setup -q

%build
# Pre-built JAR is staged reproducibly from scripts/create-jar.py.

%install
rm -rf %{buildroot}
install -d %{buildroot}%{_bindir}
install -d %{buildroot}%{_datadir}/ranisim
install -d %{buildroot}%{_datadir}/applications
install -d %{buildroot}%{_datadir}/mime/packages

sed "s|/usr/share/ranisim/ranisim-2.7.1.jar|%{_datadir}/ranisim/ranisim-%{version}.jar|g" \
    packaging/common/ranisim > %{buildroot}%{_bindir}/ranisim
chmod 0755 %{buildroot}%{_bindir}/ranisim

install -m 0644 ranisim-%{version}.jar %{buildroot}%{_datadir}/ranisim/ranisim-%{version}.jar
install -m 0644 packaging/common/ranisim.desktop %{buildroot}%{_datadir}/applications/ranisim.desktop
install -m 0644 packaging/common/ranisim-mime.xml %{buildroot}%{_datadir}/mime/packages/ranisim.xml

for size in 16 24 48 64 128; do
    install -d %{buildroot}%{_datadir}/icons/hicolor/${size}x${size}/apps
    install -m 0644 src/resources/logisim/img/logisim-icon-${size}.png \
        %{buildroot}%{_datadir}/icons/hicolor/${size}x${size}/apps/ranisim.png
done

%post
if command -v update-desktop-database >/dev/null 2>&1; then
    update-desktop-database -q %{_datadir}/applications || :
fi
if command -v update-mime-database >/dev/null 2>&1; then
    update-mime-database %{_datadir}/mime >/dev/null 2>&1 || :
fi
if command -v gtk-update-icon-cache >/dev/null 2>&1 && [ -d %{_datadir}/icons/hicolor ]; then
    gtk-update-icon-cache -q -t -f %{_datadir}/icons/hicolor || :
fi

%postun
if command -v update-desktop-database >/dev/null 2>&1; then
    update-desktop-database -q %{_datadir}/applications || :
fi
if command -v update-mime-database >/dev/null 2>&1; then
    update-mime-database %{_datadir}/mime >/dev/null 2>&1 || :
fi
if command -v gtk-update-icon-cache >/dev/null 2>&1 && [ -d %{_datadir}/icons/hicolor ]; then
    gtk-update-icon-cache -q -t -f %{_datadir}/icons/hicolor || :
fi

%files
%license COPYING.TXT
%doc README.md CHANGELOG.md
%{_bindir}/ranisim
%dir %{_datadir}/ranisim
%{_datadir}/ranisim/ranisim-%{version}.jar
%{_datadir}/applications/ranisim.desktop
%{_datadir}/mime/packages/ranisim.xml
%{_datadir}/icons/hicolor/*/apps/ranisim.png

%changelog
* Thu Dec 17 2026 Ranisim Contributors <ranisim-maintainers@users.noreply.github.com> - 2.7.1-1
- Initial Ranisim 2.7.1 RPM package with launcher, icons, and .circ MIME integration
