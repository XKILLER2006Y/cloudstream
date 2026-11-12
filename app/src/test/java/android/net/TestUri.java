package android.net;

public class TestUri extends Uri {
    public TestUri() {
        super();
    }

    @Override public boolean isHierarchical() { return true; }
    @Override public boolean isOpaque() { return false; }
    @Override public boolean isRelative() { return false; }
    @Override public boolean isAbsolute() { return true; }
    @Override public String getScheme() { return "file"; }
    @Override public String getSchemeSpecificPart() { return "///test"; }
    @Override public String getEncodedSchemeSpecificPart() { return "///test"; }
    @Override public String getAuthority() { return null; }
    @Override public String getEncodedAuthority() { return null; }
    @Override public String getUserInfo() { return null; }
    @Override public String getEncodedUserInfo() { return null; }
    @Override public String getHost() { return null; }
    @Override public int getPort() { return -1; }
    @Override public String getPath() { return "/test"; }
    @Override public String getEncodedPath() { return "/test"; }
    @Override public String getQuery() { return null; }
    @Override public String getEncodedQuery() { return null; }
    @Override public String getFragment() { return null; }
    @Override public String getEncodedFragment() { return null; }
    @Override public java.util.List<String> getPathSegments() { return java.util.Collections.emptyList(); }
    @Override public String getLastPathSegment() { return "test"; }
    @Override public Builder buildUpon() { return null; }
    @Override public int describeContents() { return 0; }
    @Override public void writeToParcel(android.os.Parcel dest, int flags) {}
    @Override public int compareTo(Uri o) { return 0; }
    @Override public int hashCode() { return 42; }
    @Override public boolean equals(Object o) { return o instanceof TestUri; }
    @Override public String toString() { return "file:///test"; }
}
